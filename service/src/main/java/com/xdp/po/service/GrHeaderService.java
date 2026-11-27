package com.xdp.po.service;

import com.xdp.po.repository.custom.StockLimitHistoryCustomRepo;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.PurchasingIdentityResolver;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.md.sdk.dto.TransactionTypeDTO;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.md.sdk.shared.TransactionTypeSharedService;
import com.xdp.po.dto.*;
import com.xdp.po.dto.projection.GrHeaderProjection;
import com.xdp.po.dto.projection.RefUsageCloseProjection;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.response.GrResponse;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.dto.search.GrHeaderSearch;
import com.xdp.po.handler.import_data.ImportHandlerFactory;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.integration.InventoryProcess;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.*;
import com.xdp.po.repository.*;
import com.xdp.po.service.base.BaseRefUsageService;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.ItemExchangeConversionEngine;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.DuplicateItemStorageValidator;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.utils.ValidateUtils;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrHeaderService
        extends BaseRefUsageService<PoTransactionDTO, GrTransactionDTO>
        implements IBaseHeaderService<GrHeaderDTO, GrHeaderSearch> {

    final PoHeaderRepo poHeaderRepo;

    final PurchasingIdentityResolver purchasingIdentities;

    final GrHeaderRepo grHeaderRepo;

    final GrTransactionRepo grTransactionRepo;

    final PoTransactionRepo poTransactionRepo;

    final RefUsageRepo refUsageRepo;

    final RefUsagePoService refUsagePoService;

    final LogSyncDataService logSyncDataService;

    final SupportService supportService;

    final WorkflowService workflowService;

    final TransactionTypeSharedService transactionTypeSharedService;

    final InventoryProcess inventoryProcess;

    final GrInvSyncConfigService grInvSyncConfigService;

    final GrReceiptExpiryService grReceiptExpiryService;

    final GrStockLimitService grStockLimitService;

    final EntityReferenceResolver entityReferenceResolver;

    final SharedItemWarehouseAPI sharedItemWarehouseAPI;

    final MdPoCatalog mdCatalog;

    final com.xdp.po.integration.InvRefClient invRefClient;

    final ExecuteCrmMdService executeCrmMdService;

    protected TransactionProcessor getTransactionProcessor() {
        return StaticContextAccessor.getBean(TransactionProcessor.class);
    }

    protected FmHandlerRegistry getFmHandlerRegistry() {
        return StaticContextAccessor.getBean(FmHandlerRegistry.class);
    }

    @Transactional(readOnly = true)
    public StockLimitResult validateStockLimit(RequestContext context, GrRequest request) {
        return grStockLimitService.preview(context, request);
    }

    public GrTransactionService getGrTransactionService() {
        return StaticContextAccessor.getBean(GrTransactionService.class);
    }

    // Hàm hỗ trợ tạo Key chuỗi an toàn (tránh lỗi null)
    private String buildCompositeKey(Object siteId, Object itemId, Object wareHouseId) {
        return String.format("%s_%s_%s", siteId, itemId, wareHouseId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void syncInventory(RequestContext context, Long headerId) {
        GrHeaderDTO header = getById(context, headerId);
        header.setInventorySynced(false);
        // Gui lai giu che do da chot cua GR; khong nhan override tu UI/cau hinh moi.
        // Chi callback tu kho moi danh dau dong bo thanh cong.
        grHeaderRepo.updateInventorySynced(context.getCompanyId(), header.getCode(), false);

        List<GrTransactionDTO> transactions = grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), headerId, Set.of(-1L), Set.of(-1L), -1).toList();

        // logic check map lại refId nếu sai
        if (header.getTransType().equals(BusinessType.GI_RET.getValue()) && header.getRefCode() != null) {
            GrHeader refGR = grHeaderRepo.findByCompanyIdAndCode(context.getCompanyId(), header.getRefCode()).orElse(null);
            if (refGR == null)
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_found_ref_code_param, header.getRefCode());
            List<GrTransaction> transactionList = grTransactionRepo.findByCompanyIdAndHeaderId(context.getCompanyId(), refGR.getId()).toList();
            Set<Long> grIds = transactionList.stream().map(GrTransaction::getId).collect(Collectors.toSet());
            Map<String, GrTransaction> grTransactionMap = transactionList.stream()
                    .collect(Collectors.toMap(
                            gr -> buildCompositeKey(gr.getSiteId(), gr.getItemId(), gr.getWarehouseId()),
                            Function.identity(),
                            (existing, replacement) -> existing // Giữ lại phần tử đầu nếu bị trùng key
                    ));
            transactions.forEach(grTransactionDTO -> {
                String dtoKey = buildCompositeKey(
                        grTransactionDTO.getSiteId(),
                        grTransactionDTO.getItemId(),
                        grTransactionDTO.getWarehouseId()
                );
                if (grTransactionDTO.getRefId() == null || !grIds.contains(grTransactionDTO.getRefId()) && grTransactionMap.containsKey(dtoKey)) {
                    GrTransaction grTransaction = grTransactionMap.get(dtoKey);
                    grTransactionDTO.setRefId(grTransaction.getId());
                }
            });
        }

        grReceiptExpiryService.validateForSync(context, header, transactions);
        inventoryProcess.syncInventory(context, header, transactions);
    }

    public GrInventoryProgressDTO inventoryProgress(RequestContext context, String code) {
        return StaticContextAccessor.getBean(GrInventoryProgressService.class).get(context, code);
    }

    public GrInventoryProgressDTO retryInventoryProgress(RequestContext context, String code) {
        return StaticContextAccessor.getBean(GrInventoryProgressService.class).refresh(context, code);
    }

    public void updateInventorySynced(RequestContext context, String code, boolean synced) {
        // Không tin boolean/snapshot cũ của callback; đọc lại lượng Kho đã commit trước khi chốt GR/FM.
        StaticContextAccessor.getBean(GrInventoryProgressService.class).callback(context, code, synced);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GrHeaderDTO> getList(RequestContext context, GrHeaderSearch search) {
        try (Stream<GrHeaderDTO> stream = grHeaderRepo.getList(
                context.getCompanyId(), search.getKeyword(), search.getIgnoreTransTypes(), search.getStatus()
        )) {
            List<GrHeaderDTO> result = stream.toList();
            refUsagePoService.enrichGrHeaders(context, result);
            return result;
        }
    }

    @Override
    public List<GrHeaderDTO> export(RequestContext context, GrHeaderSearch search) {
        final Long cid = context.getCompanyId();
        final String uid = context.getRequester();

        List<GrHeaderDTO> headers;
        Set<Long> headerIds = search.getIds();

        if (ObjectUtils.isNotEmpty(headerIds)) {
            headers = grHeaderRepo.getByIds(cid, headerIds, -1).toList();
        } else {
            Set<String> matchedGrCodes = resolveMatchedGrCodes(cid, search);
            if (matchedGrCodes != null && matchedGrCodes.isEmpty()) {
                return Collections.emptyList();
            }
            Set<String> filterGrCodes = (matchedGrCodes == null || matchedGrCodes.isEmpty())
                    ? (ObjectUtils.isNotEmpty(search.getGrHeaderCodes()) ? search.getGrHeaderCodes() : Set.of("#"))
                    : matchedGrCodes;

            if (search.getStatusWork() == -1) {
                try (Stream<GrHeaderProjection> stream = grHeaderRepo.listAll(purchasingIdentities.groupAccess(context),
                        cid, uid,
                        search.getKeyword(), search.getTransCodes(),
                        search.getFromDate(), search.getToDate(),
                        search.getFromDocumentDate(), search.getToDocumentDate(),
                        search.getCreators(), search.getStatuses(), search.getRequestStatus(),
                        filterGrCodes
                )) {
                    headers = stream.map(GrHeaderDTO::toDTO).toList();
                }
            } else {
                try (Stream<GrHeaderProjection> stream = grHeaderRepo.listWithTask(
                        cid, uid,
                        search.getKeyword(), search.getTransCodes(),
                        search.getFromDate(), search.getToDate(),
                        search.getFromDocumentDate(), search.getToDocumentDate(),
                        search.getCreators(), search.getStatuses(),
                        search.getRequestStatus(), filterGrCodes, search.getStatusWork()
                )) {
                    headers = stream.map(GrHeaderDTO::toDTO).toList();
                }
            }

            headerIds = headers.stream()
                    .map(GrHeaderDTO::getId)
                    .collect(Collectors.toSet());
        }

        if (ObjectUtils.isEmpty(headerIds)) {
            return headers;
        }

        // Lay transaction theo headerId
        Map<Long, List<GrTransactionDTO>> transactionByHeaderId =
                grTransactionRepo
                        .findByHeaderIds(cid, headerIds)
                        .collect(Collectors.groupingBy(GrTransactionDTO::getHeaderId));

        // Gan transaction vao header
        headers.forEach(h -> h.setTransactions(transactionByHeaderId.getOrDefault(h.getId(), Collections.emptyList())));
        refUsagePoService.enrichGrHeaders(context, headers);
        return headers;
    }

    @Override
    @Transactional(readOnly = true)
    public GrHeaderDTO getById(RequestContext context, Long id) {
        GrHeaderDTO dto = grHeaderRepo.getById(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrHeaderDTO.class, id));
        dto.buildConfigWorkflow();
        refUsagePoService.enrichGrHeaders(context, List.of(dto));
        enrichRefCodes(context.getCompanyId(), List.of(dto));
        enrichVendorNames(context, List.of(dto));
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public GrHeaderDTO getByCode(RequestContext context, String code) {
        GrHeaderDTO dto = grHeaderRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(GrHeaderDTO.class, code));
        refUsagePoService.enrichGrHeaders(context, List.of(dto));
        enrichRefCodes(context.getCompanyId(), List.of(dto));
        enrichVendorNames(context, List.of(dto));
        return dto;
    }

    @Override
    public TaskCountResponse countTask(RequestContext context) {
        return grHeaderRepo.countTaskSummary(purchasingIdentities.groupAccess(context), context.getCompanyId(), context.getRequester());
    }

    @Transactional(readOnly = true)
    public Page<GrHeaderDTO> search(RequestContext context, GrHeaderSearch search, Pageable pageable) {
        // 1. QUERY TRUOC: Xu ly bo loc So phieu kho (invCodes) & So hoa don (invoiceDocNos) bang JPQL
        Set<String> matchedGrCodes = resolveMatchedGrCodes(context.getCompanyId(), search);
        if (matchedGrCodes != null && matchedGrCodes.isEmpty()) {
            return Page.empty(pageable);
        }
        Set<String> filterGrCodes = (matchedGrCodes == null || matchedGrCodes.isEmpty())
                ? (ObjectUtils.isNotEmpty(search.getGrHeaderCodes()) ? search.getGrHeaderCodes() : Set.of("#"))
                : matchedGrCodes;

        if (search.getStatusWork() == -1) {
            return enrichGrPage(context, grHeaderRepo.searchAll(purchasingIdentities.groupAccess(context),
                    context.getCompanyId(),
                    context.getRequester(),
                    search.getKeyword(),
                    search.getTransCodes(),
                    search.getFromDate(),
                    search.getToDate(),
                    search.getFromDocumentDate(),
                    search.getToDocumentDate(),
                    search.getCreators(),
                    search.getStatuses(),
                    search.getRequestStatus(),
                    filterGrCodes,
                    pageable
            ).map(GrHeaderDTO::toDTO));
        }
        return enrichGrPage(context, grHeaderRepo.searchWithTask(
                context.getCompanyId(),
                context.getRequester(),
                search.getKeyword(),
                search.getTransCodes(),
                search.getFromDate(),
                search.getToDate(),
                search.getFromDocumentDate(),
                search.getToDocumentDate(),
                search.getCreators(),
                search.getStatuses(),
                search.getRequestStatus(),
                filterGrCodes,
                search.getStatusWork(),
                pageable
        ).map(GrHeaderDTO::toDTO));
    }

    private Page<GrHeaderDTO> enrichGrPage(RequestContext context, Page<GrHeaderDTO> page) {
        refUsagePoService.enrichGrHeaders(context, page.getContent());
        enrichRefCodes(context.getCompanyId(), page.getContent());
        enrichVendorNames(context, page.getContent());
        return page;
    }

    @Transactional(readOnly = true)
    public Page<GrHeaderDTO> searchForRef(
            RequestContext context, String keyword,
            String transaction, boolean remainingStock,
            Pageable pageable
    ) {
        keyword = Optional.ofNullable(keyword).orElse("#");

        return enrichGrPage(context, grHeaderRepo.searchForRef(
                context.getCompanyId(),
                keyword,
                transaction,
                remainingStock,
                pageable
        ));
    }

    @Transactional(readOnly = true)
    public List<GrHeaderDTO> getListBy(RequestContext context, GrHeaderSearch search) {
        Set<String> grHeaderCodes = ObjectUtils.isEmpty(search.getGrHeaderCodes()) ? Set.of("#") : search.getGrHeaderCodes();
        Set<String> poHeaderCodes = ObjectUtils.isEmpty(search.getPoHeaderCodes()) ? Set.of("#") : search.getPoHeaderCodes();

        try (
                // Lay danh sach du lieu GR Nhap hang ---> Lien ket voi PO
                Stream<GrTransactionDTO> stream1 = grTransactionRepo.getListBy(
                        context.getCompanyId(),
                        search.getSuppliers(),
                        grHeaderCodes,
                        poHeaderCodes,
                        search.getFromDocumentDate(),
                        search.getToDocumentDate(),
                        search.isRemainingStock(),
                        STATUS_APPROVED
                );
                // Lay danh sach du lieu GR Nhap hang ---> Lien ket GR Tra hang ---> lien ket voi PO
                Stream<GrTransactionDTO> stream2 = grTransactionRepo.getRefGrList(
                        context.getCompanyId(),
                        search.getSuppliers(),
                        grHeaderCodes,
                        poHeaderCodes,
                        search.getFromDocumentDate(),
                        search.getToDocumentDate(),
                        search.isRemainingStock(),
                        STATUS_APPROVED

                )
        ) {
            // Gop 2 Stream thanh 1 List
            List<GrTransactionDTO> resultList = Stream.concat(stream1, stream2)
                    .distinct()
                    .toList();

            // Bind du lieu
            processBindData(context, resultList);

            // Gom nhom theo grHeaderCode
            Map<Long, List<GrTransactionDTO>> grouped = resultList.stream()
                    .collect(Collectors.groupingBy(
                            GrTransactionDTO::getHeaderId,
                            LinkedHashMap::new,
                            Collectors.toList()
                    ));

            List<GrHeaderDTO> headers;
            try (Stream<GrHeaderDTO> headerStream = grHeaderRepo.getByIds(context.getCompanyId(), grouped.keySet(), STATUS_APPROVED)) {
                headers = headerStream
                        .peek(header -> {
                            List<GrTransactionDTO> transactions = grouped.getOrDefault(header.getId(), Collections.emptyList());
                            header.setTransactions(transactions);
                            header.setSupplier(transactions.getFirst().getSupplier());
                        })
                        .toList();
            }
            refUsagePoService.enrichGrHeaders(context, headers);
            enrichVendorNames(context, headers);
            return headers;
        }
    }

    @Transactional(readOnly = true)
    public List<GrHeaderDTO> getAvailableForGiReturn(RequestContext context, GrHeaderSearch search) {
        String keyword = ObjectUtils.isEmpty(search) || ObjectUtils.isEmpty(search.getKeyword())
                ? "#" : search.getKeyword();
        Set<String> vendors = new HashSet<>();
        if (ObjectUtils.isNotEmpty(search)) {
            if (ObjectUtils.isNotEmpty(search.getSuppliers())) vendors.addAll(search.getSuppliers());
            if (ObjectUtils.isNotEmpty(search.getSupplier()) && !"#".equals(search.getSupplier())) {
                vendors.add(search.getSupplier());
            }
        }
        if (vendors.isEmpty() || vendors.contains("#")) vendors = Set.of("#");
        return grHeaderRepo.findAvailableForGiReturn(context.getCompanyId(), keyword, vendors);
    }

    @Transactional
    public GrHeader create(RequestContext context, GrHeaderDTO dto) {
        validate(dto);
        // Validate du lieu
        validateAndBindTransactionType(context, dto);

        dto.setCode(generateCode(context, dto));
        // Lay cau hinh hieu luc cua company tai request; khong tin syncAuto tu payload.
        dto.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());
        GrHeader entity = GrHeader.of(context, dto);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getTransDate());

        // Tao du lieu cho Loai tra hang Nha cung cap
        getGrTransactionService().cloneTransactions(context, entity);

        return grHeaderRepo.save(entity);
    }

    @Transactional
    public GrHeader update(RequestContext context, Long id, GrHeaderDTO dto) {
        GrHeader entity = findById(context, id);
        ValidateUtils.validateStatus(entity.getStatus());
        validate(dto, entity);

        // Validate du lieu
        validateAndBindTransactionType(context, dto);

        entity.update(context, dto);
        // Nhap duoc sua thi lay lai che do moi; inventorySynced chi do callback kho thay doi.
        entity.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getTransDate());
        try (Stream<GrTransaction> stream = grTransactionRepo.findByCompanyIdAndHeaderId(context.getCompanyId(), id)) {
            List<GrTransaction> lines = stream.toList();
            grReceiptExpiryService.validateEntities(context, entity, lines, false);
        }

        GrHeader saved = grHeaderRepo.save(entity);
        grReceiptExpiryService.record(context, entity, StockLimitHistoryCustomRepo.SAVE);
        return saved;
    }

    @Transactional
    public GrResponse createV2(RequestContext context, GrRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getHeader())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        GrHeaderDTO dto = request.getHeader();

        validate(dto);
        // Validate du lieu
        validateAndBindTransactionType(context, dto);

        dto.init(context);
        dto.setCode(generateCode(context, dto));
        dto.processTransaction();
        dto.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());

        Map<Long, List<InfoMessageDTO>> infoMessages = getTransactionProcessor().process(
                context,
                dto.getTransType(),
                dto,
                request.getItem()
        );

        // Có lỗi theo dòng thì processor chưa lưu phiếu; trả lỗi gốc trước khi đọc lại ID vừa sinh.
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            return new GrResponse().buildInfoResponse(dto, infoMessages);
        }

        GrHeaderDTO reloaded = getById(context, dto.getId());
        if (reloaded != null) {
            reloaded.setStockLimit(dto.getStockLimit());
            dto = reloaded;
        }

        return new GrResponse().buildInfoResponse(dto, infoMessages);
    }

    @Transactional
    public GrResponse updateV2(RequestContext context, Long id, GrRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getHeader())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        GrHeaderDTO exists = getById(context, id);
        GrHeaderDTO dto = request.getHeader();

        // Sau khi gui phe duyet/da duyet thi khong duoc phep thay doi du lieu.
        ValidateUtils.validateStatus(exists.getStatus());

        boolean changedGiReturnRefCode = Objects.equals(BusinessType.GI_RET.getValue(), exists.getTransType())
                && !Objects.equals(dto.getRefCode(), exists.getRefCode());

        validate(dto, exists);
        // Validate du lieu
        validateAndBindTransactionType(context, dto);

        exists.update(context, dto);
        exists.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());

        if (changedGiReturnRefCode) {
            bindDeleteIdsWhenGiReturnRefCodeChanged(context, exists.getId(), request);
        }

        Map<Long, List<InfoMessageDTO>> infoMessages = getTransactionProcessor().process(
                context,
                exists.getTransType(),
                exists,
                request.getItem()
        );

        GrHeaderDTO reloaded = getById(context, id);
        if (reloaded != null) {
            reloaded.setStockLimit(exists.getStockLimit());
            exists = reloaded;
        }

        return new GrResponse().buildInfoResponse(exists, infoMessages);
    }

    private void bindDeleteIdsWhenGiReturnRefCodeChanged(
            RequestContext context, Long headerId, GrRequest request
    ) {
        TransactionRequest<GrTransactionDTO> itemRequest = request.getItem();
        if (ObjectUtils.isEmpty(itemRequest)) {
            itemRequest = new TransactionRequest<>();
            itemRequest.setTransactions(Collections.emptyList());
            request.setItem(itemRequest);
        }

        Set<Long> deleteIds = new HashSet<>();
        if (ObjectUtils.isNotEmpty(itemRequest.getDeleteIds())) {
            deleteIds.addAll(itemRequest.getDeleteIds());
            deleteIds.remove(-1L);
        }
        deleteIds.addAll(grTransactionRepo.findIdsByCompanyIdAndHeaderId(
                context.getCompanyId(), headerId));
        itemRequest.setDeleteIds(deleteIds.isEmpty() ? Set.of(-1L) : deleteIds);

        if (ObjectUtils.isEmpty(itemRequest.getTransactions())) {
            itemRequest.setTransactions(Collections.emptyList());
        }
    }

    @Transactional
    public GrHeader changeStatus(RequestContext context, Long id, Integer status) {
        GrHeader entity = findById(context, id);
        entity.changeStatus(context, status);
        return grHeaderRepo.save(entity);
    }

    @Transactional(readOnly = true)
    public GrHeader findById(RequestContext context, Long id) {
        return grHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrHeader.class, id));
    }

    @Transactional(readOnly = true)
    public List<GrHeader> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<GrHeader> stream = grHeaderRepo.findByCompanyIdAndIdIn(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<GrHeaderDTO> inventoryReferences(RequestContext context, String keyword, Long siteId, Pageable pageable) {
        return grHeaderRepo.inventoryReferences(context.getCompanyId(), STATUS_APPROVED,
                        keyword == null || "#".equals(keyword) ? "" : keyword.trim(),
                        siteId == null ? -1L : siteId, pageable)
                .stream().map(header -> MapperUtils.copy(header, new GrHeaderDTO())).toList();
    }

    @Transactional(readOnly = true)
    public List<GrHeaderDTO> getByCodes(RequestContext context, Set<String> codes) {
        try (Stream<GrHeaderDTO> stream = grHeaderRepo.getByCodes(context.getCompanyId(), codes)) {
            List<GrHeaderDTO> result = stream.toList();
            refUsagePoService.enrichGrHeaders(context, result);
            return result;
        }
    }

    /*@Transactional
    public void calculateTotalAmount(RequestContext context, GrHeader header, Set<Long> ignoreTransactionIds) {
        if (ObjectUtils.isEmpty(header)) {
            return;
        }

        BigDecimal totalAmount = grTransactionRepo
                .getGrTransactionBy(context.getCompanyId(), header.getId(), ignoreTransactionIds)
                .map(GrTransaction::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        header.setTotalAmount(totalAmount);
        grHeaderRepo.save(header);
    }*/

    public GrHeader closeData(RequestContext context, Long id) {
        return StaticContextAccessor.getBean(GrInventoryProgressService.class).closeManually(context, id);
    }

    @Transactional
    public void closeDataGRWithInvoiceAP(RequestContext context, Set<String> grHeaderCodes) {
        if (ObjectUtils.isEmpty(grHeaderCodes)) {
            return;
        }

        // Xu ly lay thong tin phieu da su dung het
        Set<String> closeHeaderCodes = getCloseHeaderCodesByRefUsage(context, grHeaderCodes, BusinessType.GR);

        // Cap nhap du lieu
        if (ObjectUtils.isNotEmpty(closeHeaderCodes)) {
            int updateRecord = grHeaderRepo.updateRequestStatusClose(context.getCompanyId(), closeHeaderCodes, Instant.now());
            log.info("---> GrHeaderService.syncCloseDataAPWithGR() ---> Updated {} GrHeader records to requestStatus=close", updateRecord);

            closeHeaderCodes.forEach(headerCode -> {
                log.info("---> Close Data With FM ---> INVOICE AP WITH GR ---> Header Code: {}", headerCode);
                getFmHandlerRegistry().closeDataStrict(context, BusinessType.GR.getValue(), headerCode);
            });
        }
    }

    @Transactional
    public FMResponse checkDataFM(RequestContext context, Long id) {
        return getFmHandlerRegistry().checkData(context, BusinessType.GR.getValue(), id);
    }

    @Transactional
    public void cancelDataWithInvAndFM(RequestContext context, Set<String> codes) {
        if (ObjectUtils.isEmpty(codes)) {
            return;
        }

        Set<Long> headerIds = new HashSet<>();
        Set<String> approvedCodes = new HashSet<>();

        List<GrHeader> approvedHeaders;
        try (Stream<GrHeader> stream = grHeaderRepo.findByCompanyIdAndCodeIn(context.getCompanyId(), codes)) {
            approvedHeaders = stream
                    .filter(h -> STATUS_APPROVED.equals(h.getStatus()))
                    .filter(h -> Boolean.TRUE.equals(h.getSyncAuto()))
                    .peek(x -> {
                        headerIds.add(x.getId());
                        approvedCodes.add(x.getCode());
                    })
                    .toList();
        }
        if (ObjectUtils.isEmpty(approvedHeaders)) {
            return;
        }

        try {
            Set<Long> sourceIds = grTransactionRepo.inventoryLines(context.getCompanyId(), approvedCodes, STATUS_APPROVED)
                    .stream().map(GrTransaction::getId).collect(Collectors.toSet());
            if (!sourceIds.isEmpty()) grTransactionRepo.lockInventorySources(context.getCompanyId(), sourceIds);
            if (refUsageRepo.findInventoryUsage(context.getCompanyId(), BusinessType.GR.getValue(), approvedCodes,
                    ENTITY_ACTIVE).stream().anyMatch(u -> MapUtils.safe(u.getBaseQuantity()).signum() > 0)) {
                throw new BusinessException(ValidationCode.gr_header_inventory_cancel_in_use);
            }
            // Huy GR-PO RefUsage
            cancelRefUsageGRPO(context, approvedCodes);

            // Cap nhap trang thai
            approvedHeaders.forEach(h -> h.changeStatus(context, ApplicationConstants.STATUS_CANCELLED));
            grHeaderRepo.saveAll(approvedHeaders);

            // Cap nhap trang thai PO sang Open neu bi dong do GR
            int count = poHeaderRepo.updatePoHeaderOrderStatusOpenByGrCode(context.getCompanyId(), approvedCodes);
            log.info(
                    "---> GrHeaderService.cancelDataWithInvAndFM() ---> Update PO OrderStatus to OPEN, Count: {}, by GR Codes: {}",
                    count, String.join(", ", approvedCodes)
            );

            // Huy FM (Ngan sach)
            for (Long headerId : headerIds) {
                getFmHandlerRegistry().cancelData(
                        context,
                        BusinessType.GR.getValue(),
                        headerId
                );
            }
        } catch (Exception e) {
            throw new BusinessException(e.getMessage(), e);
        }
    }

    /*@Transactional
    public FMResponse startRequest(RequestContext context, Long id) {
        int processStatus = ApplicationConstants.STATUS_PENDING;

        // 1. Lay entity
        GrHeader entity = grHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrHeader.class, id));

        // 2. Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getTransDate());

        // 3. Validate
        ValidateUtils.validateStatus(entity.getStatus());

        // Danh sach giao dich
        List<GrTransaction> grTransactions = grTransactionRepo
                .findByCompanyIdAndHeaderId(context.getCompanyId(), id).toList();

        if (ObjectUtils.isEmpty(grTransactions)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_blank_transaction);
        }

        Set<String> refHeaderCodes = grTransactions.stream()
                .map(GrTransaction::getRefHeaderCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        validateHasTransaction(context, id);

        // 4. Kiem tra cau hinh quy trinh
        String entityName = StringUtils.toEntityName(GrHeader.class);
        WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, null);

        log.info("---> GrHeaderService.startRequest() ---> workflowCode: {}, entityName: {}",
                workflowConfig.getWorkflowCode(), entityName);

        FMResponse fmResponse;

        // Flags de rollback
        boolean refUsageCreated = false;
        boolean fmCreated = false;
        boolean workflowStarted = false;

        try {
            // 5.1 SAVE RefUsage (commit ngay ---> Vi dung connection jdbc)
            if (!Objects.equals(BusinessType.GI_RET.getValue(), entity.getTransType())
                    && ObjectUtils.isEmpty(entity.getRefCode())) {
                handleRefUsage(
                        context, entity.getTransType(), entity.getCode(), entity.getId(),
                        BaseRefUsageService.ActionType.SAVE, false
                );
                refUsageCreated = true;
            }

            // 5.2 FM createData (commit ngay ---> Vi goi sang service khac va luu)
            fmResponse = getFmHandlerRegistry().createData(
                    context,
                    BusinessType.GR.getValue(),
                    id,
                    processStatus
            );
            fmCreated = true;

            // 5.3 Gui Workflow (Co the fail)
            *//*GrHeader result = workflowService.startRequest(
                    entity,
                    context.getCompanyId(),
                    context.getRequester(),
                    entityName,
                    null,
                    workflowConfig.getWorkflowCode(),
                    entity.getName(),
                    context.getLocale(),
                    entity.getId()
            );*//*
            workflowStarted = true;

            // 6. Update status
            entity.setStatus(ApplicationConstants.STATUS_PENDING);
            grHeaderRepo.save(entity);

            if (ObjectUtils.isNotEmpty(refHeaderCodes)) {
                // 8. Update Remain
                int countUpdateRemain = grTransactionRepo.updateUsedRemainQtyAtTime(context.getCompanyId(), refHeaderCodes);
                log.warn(
                        "---> GrHeaderService.startRequest() ---> Update Remain Count: {}, by HeaderCodes: {}",
                        countUpdateRemain, String.join(", ", refHeaderCodes)
                );
            }

            return fmResponse;

        } catch (Exception e) {
            log.error("---> GrHeaderService.startRequest() ---> FAILED: {}", e.getMessage(), e);
            throw new BusinessException(e.getMessage());
        } finally {
            boolean fmFailed = !fmCreated;
            boolean wfFailed = fmCreated && !workflowStarted;
            log.warn("---> Running rollback in finally() ...");

            // ===== TH 1: Loi FM =====
            if (fmFailed) {
                log.warn("---> FM FAILED → rollback RefUsage");

                if (refUsageCreated) {
                    try {
                        handleRefUsage(context, entity.getTransType(), entity.getCode(), entity.getId(),
                                BaseRefUsageService.ActionType.CANCEL, false);
                    } catch (Exception exRef) {
                        log.error("---> RefUsage rollback FAILED: {}", exRef.getMessage(), exRef);
                    }
                }
            }

            // ===== TH2: Loi Workflow =====
            else if (wfFailed) {
                log.warn("---> WORKFLOW FAILED → rollback FM + RefUsage");

                // Rollback FM
                try {
                    getFmHandlerRegistry().deleteData(context, BusinessType.GR.getValue(), id);
                } catch (Exception exFM) {
                    log.error("---> FM rollback FAILED: {}", exFM.getMessage(), exFM);
                }

                // Rollback RefUsage
                if (refUsageCreated) {
                    try {
                        handleRefUsage(context, entity.getTransType(), entity.getCode(), entity.getId(),
                                BaseRefUsageService.ActionType.CANCEL, false);
                    } catch (Exception exRef) {
                        log.error("---> RefUsage rollback FAILED: {}", exRef.getMessage(), exRef);
                    }
                }
            }
        }
    }*/

    @Transactional(rollbackFor = Exception.class)
    public FMResponse startRequest(RequestContext context, Long id) {
        return startRequest(context, id, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public FMResponse sendRequestWithoutWorkflow(RequestContext context, Long id) {
        return startRequest(context, id, false);
    }

    private FMResponse startRequest(RequestContext context, Long id, boolean startWorkflow) {
        int processStatus = ApplicationConstants.STATUS_PENDING;

        // 1. Lay entity
        GrHeader entity = grHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrHeader.class, id));

        // 2. Kiem tra chan ky
        supportService.checkIsOpenPeriod(
                context,
                ApplicationConstants.MODULE_ID.PO,
                entity.getTransDate()
        );

        // 3. Validate
        ValidateUtils.validateStatus(entity.getStatus());

        List<GrTransaction> grTransactions = grTransactionRepo
                .findByCompanyIdAndHeaderId(context.getCompanyId(), id)
                .toList();

        if (ObjectUtils.isEmpty(grTransactions)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_blank_transaction);
        }
        if (!Objects.equals(BusinessType.GI_RET.getValue(), entity.getTransType())
                && ObjectUtils.isEmpty(entity.getRefCode())) {
            DuplicateItemStorageValidator.validateGrEntities(grTransactions, context, entityReferenceResolver);
        }

        Set<String> refHeaderCodes = grTransactions.stream()
                .map(GrTransaction::getRefHeaderCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        validateHasTransaction(context, id);

        // Chot lai che do tai lan gui duyet, ap dung ca gui co/khong workflow.
        // Sau moc nay phe duyet/sync lai/huy dung mode da luu, khong doc cau hinh moi.
        entity.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());
        // Chụp và đóng băng trước mọi side effect FM/RefUsage/workflow.
        grReceiptExpiryService.validateEntities(context, entity, grTransactions, true);

        // 4. Kiem tra cau hinh quy trinh
        String entityName = StringUtils.toEntityName(GrHeader.class);

        FMResponse fmResponse;

        boolean refUsageCreated = false;
        boolean fmCreated;

        // 5.1 Save RefUsage
        try {
            if (canHandleRefUsage(entity)) {
                handleRefUsage(
                        context,
                        entity.getTransType(),
                        entity.getCode(),
                        entity.getId(),
                        BaseRefUsageService.ActionType.SAVE,
                        false
                );

                refUsageCreated = true;
            }
        } catch (Exception ex) {
            log.error("---> Save RefUsage FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 5.2 FM createData
        try {
            fmResponse = getFmHandlerRegistry().createData(
                    context,
                    BusinessType.GR.getValue(),
                    id,
                    processStatus
            );

            fmCreated = true;
        } catch (Exception ex) {
            // The remote call may have succeeded before a timeout/transport error.
            rollbackFm(context, id, true);
            rollbackRefUsage(context, entity, refUsageCreated);
            log.error("---> Create FM FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 6. Update status
        try {
            entity.setStatus(ApplicationConstants.STATUS_PENDING);
            grHeaderRepo.saveAndFlush(entity);
            grTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
        } catch (Exception ex) {
            rollbackFm(context, id, fmCreated);
            rollbackRefUsage(context, entity, refUsageCreated);

            log.error("---> Update GR Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 7. Update Remain
        try {
            if (ObjectUtils.isNotEmpty(refHeaderCodes)) {
                int countUpdateRemain = grTransactionRepo.updateUsedRemainQtyAtTime(
                        context.getCompanyId(),
                        refHeaderCodes
                );

                log.warn(
                        "---> GrHeaderService.startRequest() ---> Update Remain Count: {}, by HeaderCodes: {}",
                        countUpdateRemain,
                        String.join(", ", refHeaderCodes)
                );
            }
        } catch (Exception ex) {
            rollbackFm(context, id, fmCreated);
            rollbackRefUsage(context, entity, refUsageCreated);

            log.error("---> Update Remain FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        grReceiptExpiryService.record(context, entity, StockLimitHistoryCustomRepo.SUBMIT);

        // 8. Workflow is deliberately the final side effect. All local writes have
        // executed in the current transaction; a workflow error rolls them all back.
        if (startWorkflow) {
            try {
                Map<String, Object> variables = MapUtils.processMapperData(
                        JsonObject.mapFrom(entity).getMap()
                );

                workflowService.startRequest(
                        context,
                        entity.getId(),
                        entityName,
                        WorkflowRootType.GR.name(),
                        entity.getName(),
                        variables
                );
            } catch (Exception ex) {
                // Compensate a possibly-created remote workflow (for example on timeout).
                rollbackWorkflow(context, entity, entityName, true);
                rollbackFm(context, id, fmCreated);
                rollbackRefUsage(context, entity, refUsageCreated);
                log.error("---> Start Workflow FAILED: {}", ex.getMessage(), ex);
                throw new BusinessException(ex.getMessage());
            }
        }

        fmResponse.setStockLimit(entity.getStockLimit());
        return fmResponse;
    }

    private boolean canHandleRefUsage(GrHeader entity) {
        return !Objects.equals(BusinessType.GI_RET.getValue(), entity.getTransType())
                && ObjectUtils.isEmpty(entity.getRefCode());
    }

    private void rollbackFm(
            RequestContext context,
            Long id,
            boolean fmCreated
    ) {
        if (!fmCreated) {
            return;
        }

        try {
            getFmHandlerRegistry().deleteData(
                    context,
                    BusinessType.GR.getValue(),
                    id
            );
        } catch (Exception ex) {
            log.error("---> Rollback FM FAILED: {}", ex.getMessage(), ex);
        }
    }

    private void rollbackRefUsage(
            RequestContext context,
            GrHeader entity,
            boolean refUsageCreated
    ) {
        if (!refUsageCreated) {
            return;
        }

        try {
            handleRefUsage(
                    context,
                    entity.getTransType(),
                    entity.getCode(),
                    entity.getId(),
                    BaseRefUsageService.ActionType.CANCEL,
                    false
            );
        } catch (Exception ex) {
            log.error("---> Rollback RefUsage FAILED: {}", ex.getMessage(), ex);
        }
    }

    private void rollbackWorkflow(
            RequestContext context,
            GrHeader entity,
            String entityName,
            boolean workflowStarted
    ) {
        if (!workflowStarted) {
            return;
        }

        try {
            workflowService.cancelRequest(
                    context,
                    entity.getId(),
                    entityName,
                    WorkflowRootType.GR.name()
            );
        } catch (Exception ex) {
            log.error("---> Rollback Workflow FAILED: {}", ex.getMessage(), ex);
        }
    }

    /*@Transactional
    public FMResponse cancelRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Integer processStatus = Optional.ofNullable(status).orElse(ApplicationConstants.STATUS_CANCELLED);

        // Validate trang thai
        ValidateUtils.validateStatusCancel(processStatus);

        // 1. Lay entity
        GrHeader entity = grHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(GrHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        try {
            // 2. Neu NEW → update truc tiep khong can qua workflow
            if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
                entity.setStatus(processStatus);
                grHeaderRepo.save(entity);
                return null;
            }

            // 3. Xu ly huy du lieu so luong tham chieu
            if (!Objects.equals(BusinessType.GI_RET.getValue(), entity.getTransType()) && ObjectUtils.isEmpty(entity.getRefCode())) {
                handleRefUsage(context, entity.getTransType(), entity.getCode(), entity.getId(), ActionType.CANCEL, false);
            }

            // 4. Workflow cancel
            // GrHeader result = workflowService.cancelRequest(entity, context.getCompanyId(), context.getRequester());
            entity.setStatus(processStatus);
            grHeaderRepo.save(entity);

            // 5. FM Handler (success)
            return getFmHandlerRegistry().changeStatusData(
                    context,
                    BusinessType.GR.getValue(),
                    rootId,
                    processStatus
            );
        } catch (Exception e) {
            log.error("---> GrHeaderService.cancelRequest() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(e);
        }
    }*/

    @Transactional
    public FMResponse cancelRequest(RequestContext context, Integer status, WorkflowRequest request) {
        return cancelRequest(context, status, request, true);
    }

    private FMResponse cancelRequest(
            RequestContext context,
            Integer status,
            WorkflowRequest request,
            boolean cancelWorkflow
    ) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Integer processStatus = Optional.ofNullable(status).orElse(ApplicationConstants.STATUS_CANCELLED);

        ValidateUtils.validateStatusCancel(processStatus);

        GrHeader entity = grHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(GrHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        // NEW -> cancel trực tiếp
        if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
            try {
                entity.setStatus(processStatus);
                grHeaderRepo.save(entity);
                grTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
                return null;
            } catch (Exception ex) {
                log.error("---> Cancel GR NEW FAILED: {}", ex.getMessage(), ex);
                throw new BusinessException(ex.getMessage());
            }
        }

        String entityName = StringUtils.toEntityName(GrHeader.class);

        // 1. Workflow cancel
        if (cancelWorkflow) {
            try {
                workflowService.cancelRequest(
                        context,
                        entity.getId(),
                        entityName,
                        WorkflowRootType.GR.name()
                );
            } catch (Exception ex) {
                log.error("---> Workflow Cancel FAILED: {}", ex.getMessage(), ex);
                throw new BusinessException(ex.getMessage());
            }
        }

        // 2. RefUsage cancel
        try {
            if (canHandleRefUsage(entity)) {
                handleRefUsage(
                        context,
                        entity.getTransType(),
                        entity.getCode(),
                        entity.getId(),
                        ActionType.CANCEL,
                        false
                );
            }
        } catch (Exception ex) {
            log.error("---> Cancel RefUsage FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 3. Update status
        try {
            entity.setStatus(processStatus);
            grHeaderRepo.save(entity);
            grTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
        } catch (Exception ex) {
            log.error("---> Update GR Cancel Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 4. FM change status
        try {
            return getFmHandlerRegistry().changeStatusData(
                    context,
                    BusinessType.GR.getValue(),
                    rootId,
                    processStatus
            );
        } catch (Exception ex) {
            log.error("---> FM Change Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }
    }

    @Transactional
    public FMResponse cancelSupportRequest(RequestContext context, WorkflowRequest request) {
        return cancelSupportRequest(context, request, true);
    }

    @Transactional
    public FMResponse cancelSupportRequest(
            RequestContext context,
            WorkflowRequest request,
            boolean cancelWorkflow
    ) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        GrHeader entity = grHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(GrHeader.class, rootId));
        validateSupportCancellationStatus(entity.getStatus());
        return cancelRequest(context, ApplicationConstants.STATUS_CANCELLED, request, cancelWorkflow);
    }

    private void validateSupportCancellationStatus(Integer status) {
        if (!Set.of(ApplicationConstants.STATUS_APPROVED, ApplicationConstants.STATUS_PENDING).contains(status)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        ValidateUtils.validateInput(rootId);

        // 1. Lay entity
        GrHeader entity = grHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        try {
            // 2. Kiem tra chan ky
            supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getTransDate());

            // 3. Update status & state
            entity.setStatus(status);

            boolean hasError = false;
            if (CompareUtil.compare(status, ApplicationConstants.STATUS_APPROVED)) {
                // Xu ly luu log
                Instant start = Instant.now();
                String method = "GrHeaderService ---> finishRequest() ---> Type: " + entity.getType();
                LogSyncData logSyncData = LogSyncData.of(context, entity.getCode(), method, entity.getType(), ApplicationConstants.LogSyncDataStatus.INIT.name());

                try {
                    // Xu ly chuyen ve Kho
                    boolean allowType = Set.of(BusinessType.GR_PO.getValue(), BusinessType.GI_RET.getValue()).contains(entity.getTransType());
                    if (status.equals(ApplicationConstants.STATUS_APPROVED) && allowType) {
                        log.info("---> GrHeaderService.finishRequest() ---> Process Calculation for HeaderCode: {}, TransType: {}", entity.getCode(), entity.getTransType());
                        syncInventory(context, entity.getId());
                    }
                    // Đăng ký sau publish: ngân sách PO nguồn chậm/lỗi không trì hoãn phát sự kiện Kho.
                    processCloseStatus(context, entity.getId());
                } catch (Exception e) {
                    hasError = true;
                    logSyncData.setStatus(ApplicationConstants.ENTITY_INACTIVE);
                    logSyncData.setState(ApplicationConstants.LogSyncDataStatus.ERROR.name());
                    logSyncData.setMessageError(e.getMessage());
                    logSyncData.setStackTrace(ExceptionUtils.getStackTrace(e));

                    log.error("---> GrHeaderService.finishRequest() ---> Exception: {}", e.getMessage(), e);
                } finally {
                    Instant end = Instant.now();

                    logSyncData.setEndDate(end);
                    logSyncData.setTimeSync(Duration.between(start, end).toMillis() / 1000.0);
                    logSyncData.setModifiedDate(end);
                    logSyncData.setUpdateBy(context.getRequester());

                    if (!hasError) {
                        logSyncData.setStatus(ApplicationConstants.ENTITY_ACTIVE);
                        logSyncData.setState(ApplicationConstants.LogSyncDataStatus.SUCCESS.name());
                    }

                    logSyncDataService.saveLog(logSyncData);
                }

                if (hasError) {
                    log.error("---> GrHeaderService.finishRequest() ---> Error rollback status: {}", prevStatus);
                    entity.setStatus(prevStatus);
                }
            }

            grHeaderRepo.save(entity);
            grTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), status);

            if (!hasError) {
                // 4. Success → FM Handler
                try {
                    getFmHandlerRegistry().changeStatusData(
                            context,
                            BusinessType.GR.getValue(),
                            rootId,
                            status
                    );
                } catch (Exception e) {
                    log.error("---> GrHeaderService.finishRequest() ---> FM changeStatusData() ---> Error: {}", e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("---> GrHeaderService.finishRequest() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(e);
        }
    }

    private void validateAndBindTransactionType(RequestContext context, GrHeaderDTO dto) {
        TransactionTypeDTO typeDTO = transactionTypeSharedService.getByCode(
                context.getCompanyId(),
                context.getRequester(),
                dto.getTransCode()
        );

        if (ObjectUtils.isEmpty(typeDTO)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_found_transaction_type);
        }

        String type = typeDTO.getType();
        if (StringUtils.isBlank(type)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_found_trans_code);
        }

        dto.setTransType(type);
        validateGiReturnReferenceHeader(context, dto);
    }

    private void validateGiReturnReferenceHeader(RequestContext context, GrHeaderDTO dto) {
        if (!Objects.equals(BusinessType.GI_RET.getValue(), dto.getTransType())) {
            return;
        }
        if (ObjectUtils.isEmpty(dto.getRefCode())) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_ref_code);
        }

        GrHeader referenceHeader = grHeaderRepo
                .findByCompanyIdAndCode(context.getCompanyId(), dto.getRefCode())
                .orElseThrow(() -> new BusinessException(ValidationCode.gr_header_not_found));

        boolean approvedOriginalGr = Objects.equals(STATUS_APPROVED, referenceHeader.getStatus())
                && Objects.equals(BusinessType.GR.getValue(), referenceHeader.getTransaction())
                && !Objects.equals(BusinessType.GI_RET.getValue(), referenceHeader.getTransType());
        if (!approvedOriginalGr) {
            throw new BusinessException(ValidationCode.gr_header_gi_return_invalid_source_status);
        }
    }

    private void validate(GrHeaderDTO dto) {
        validateRequired(dto);
    }

    private void validate(GrHeaderDTO dto, GrHeader entity) {
        validateRequired(dto);

        if (ObjectUtils.isNotEmpty(entity)) {
            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ValidationCode.gr_header_not_change_code);
            }
            if (!Objects.equals(dto.getTransCode(), entity.getTransCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_change_trans_code);
            }
            // Loai tra hang NCC khong duoc phep thay doi ma tham chieu
            if (Objects.equals(BusinessType.GI_RET.getValue(), entity.getTransType())
                    && !Objects.equals(dto.getRefCode(), entity.getRefCode())) {
                throw new BusinessException(ValidationCode.gr_header_not_change_ref_code);
            }
        }
    }

    private void validate(GrHeaderDTO dto, GrHeaderDTO exists) {
        validateRequired(dto);

        if (ObjectUtils.isNotEmpty(exists)) {
            if (!Objects.equals(dto.getCode(), exists.getCode())) {
                throw new BusinessException(ValidationCode.gr_header_not_change_code);
            }
            if (!Objects.equals(dto.getTransCode(), exists.getTransCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_change_trans_code);
            }
            // GI-RET duoc phep doi refCode khi con o trang thai co the cap nhat.
            // Toan bo giao dich cua refCode cu se duoc BE tu dong dua vao deleteIds.
        }
    }

    private void validateRequired(GrHeaderDTO dto) {
        if (ObjectUtils.isEmpty(dto.getType())) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_type);
        }
        if (ObjectUtils.isEmpty(dto.getTransCode())) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_trans_code);
        }
        if (ObjectUtils.isEmpty(dto.getCurrency())) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(dto.getExchangeRate())) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_exchange_rate);
        }
        if (ObjectUtils.isEmpty(dto.getPeriod())) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_period);
        }
    }

    public void processBindData(RequestContext context, List<GrTransactionDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        entityReferenceResolver.resolveGrTransactions(context, list);

        Set<String> itemCodes = new HashSet<>();
        List<InfoExchangeDTO> exchangeRequests = new ArrayList<>();

        // Build du lieu Exchanges
        list.forEach(dto -> {
            if (ObjectUtils.isNotEmpty(dto.getItemCode())) {
                itemCodes.add(dto.getItemCode());
            }

            exchangeRequests.add(
                    InfoExchangeDTO.builder()
                            .siteCode(dto.getSiteCode())
                            .warehouseCode(dto.getWarehouseCode())
                            .itemCode(dto.getItemCode())
                            .build()
            );
        });

        // Load Item
        Map<String, ItemDTO> itemDTOByMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                mdCatalog.itemsWithExchangesByCodes(context, itemCodes));

        // Info Exchange
        List<InfoExchangeDTO> infoExchanges = sharedItemWarehouseAPI.getInfoExchanges(context, exchangeRequests);

        Map<String, List<InfoExchangeDTO>> infoExchangeDTOByMap =
                ObjectUtils.isNotEmpty(infoExchanges)
                        ? infoExchanges.stream()
                        .collect(Collectors.groupingBy(item ->
                                StringUtils.buildMultiKey(
                                        item.getSiteCode(),
                                        item.getWarehouseCode(),
                                        item.getItemCode()
                                )))
                        : Collections.emptyMap();

        list.stream()
                .filter(dto -> {
                    ItemDTO item = itemDTOByMap.get(dto.getItemCode());
                    return ObjectUtils.isNotEmpty(item) && ItemType.isItem(item.getItemType());
                })
                .forEach(dto -> {
                    ItemDTO item = itemDTOByMap.get(dto.getItemCode());
                    dto.setItemCode(item.getCode());
                    dto.setItemName(item.getName());

                    if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                        dto.setUnitBase(item.getUnit());
                    }

                    String key = StringUtils.buildMultiKey(dto.getSiteCode(), dto.getWarehouseCode(), dto.getItemCode());
                    dto.setInfoExchanges(infoExchangeDTOByMap.get(key));
                });
    }

    public String generateCode(RequestContext context, GrHeaderDTO dto) {
        Map<String, Object> dataReplace = new HashMap<>();
        if (dto != null) {
            if (StringUtils.isNotBlank(dto.getTransType())) {
                dataReplace.put(GenCodeType.TRANSTYPE.getValue(), dto.getTransType());
            }

            Instant transDate = dto.getTransDate() != null ? dto.getTransDate() : context.getRequestTime();

            String dateIso = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ")
                    .withZone(ZoneId.of("Asia/Ho_Chi_Minh"))
                    .format(transDate);

            dataReplace.put("date", dateIso);
        }
        return supportService.generateCode(context, EntityType.gr_header, dataReplace);
    }

    private void validateHasTransaction(RequestContext context, Long headerId) {
        boolean exists = grTransactionRepo
                .findByCompanyIdAndHeaderId(context.getCompanyId(), headerId)
                .findAny()
                .isPresent();

        if (!exists) {
            throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_blank_transaction);
        }
    }

    private void processCloseStatus(RequestContext context, Long headerId) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) return;
        GrHeader header = grHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), headerId).orElseThrow();
        String grCode = header.getCode();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    StaticContextAccessor.getBean(GrInventoryProgressService.class).closeSourceOrders(context, headerId);
                } catch (RuntimeException failure) {
                    LogSyncData entry = LogSyncData.of(context, grCode, "PO_BUDGET_CLOSE",
                            BusinessType.GR_PO.getValue(), LogSyncDataStatus.ERROR.name());
                    entry.setEndDate(Instant.now());
                    entry.setMessageError(failure.getMessage());
                    try {
                        logSyncDataService.saveLog(entry);
                    } catch (RuntimeException logFailure) {
                        log.error("Cannot persist source PO closure failure: {}", grCode, logFailure);
                    }
                    log.error("Source PO budget closure failed after GR commit: {}", grCode, failure);
                }
            }
        });
    }

    public Set<String> getCloseHeaderCodesByRefUsage(
            RequestContext context,
            Set<String> refHeaderCodes,
            BusinessType type
    ) {
        if (ObjectUtils.isEmpty(refHeaderCodes)) {
            return Collections.emptySet();
        }

        return switch (type) {
            case PO -> getClosePoHeaderCodes(context, refHeaderCodes);
            case GR -> getCloseGrHeaderCodes(context, refHeaderCodes);
            default -> Collections.emptySet();
        };
    }

    private Set<String> getClosePoHeaderCodes(
            RequestContext context,
            Set<String> refHeaderCodes
    ) {
        List<RefUsageCloseProjection> usages;

        try (Stream<RefUsageCloseProjection> stream =
                     refUsageRepo.getRefUsageCloseSummaryWithPO(
                             context.getCompanyId(),
                             refHeaderCodes
                     )) {
            usages = stream.toList();
        }

        if (ObjectUtils.isEmpty(usages)) {
            return Collections.emptySet();
        }

        Map<String, BigDecimal> remainMap = usages.stream()
                .collect(Collectors.toMap(
                        RefUsageCloseProjection::getSourceCode,
                        dto -> Optional.ofNullable(dto.getRemainQuantity()).orElse(BigDecimal.ZERO),
                        BigDecimal::add
                ));

        Set<Long> sourceTransIds = usages.stream()
                .map(RefUsageCloseProjection::getSourceTransId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(sourceTransIds)) {
            return Collections.emptySet();
        }

        Set<String> headerCodesHasNotUsedTrans =
                poTransactionRepo.findPoHeaderCodesHasTransactionNotUsed(
                        context.getCompanyId(),
                        refHeaderCodes,
                        sourceTransIds
                );

        return remainMap.entrySet()
                .stream()
                .filter(entry -> entry.getValue().compareTo(ApplicationConstants.EPSILON) <= 0)
                .map(Map.Entry::getKey)
                .filter(code -> !headerCodesHasNotUsedTrans.contains(code))
                .collect(Collectors.toSet());
    }

    private Set<String> getCloseGrHeaderCodes(
            RequestContext context,
            Set<String> refHeaderCodes
    ) {
        List<RefUsageWithSummaryDTO> usages;

        try (Stream<RefUsageWithSummaryDTO> stream =
                     refUsageRepo.getRefUsageSummaryWithGRAndAP(
                             context.getCompanyId(),
                             refHeaderCodes
                     )) {
            usages = stream.toList();
        }

        if (ObjectUtils.isEmpty(usages)) {
            return Collections.emptySet();
        }

        Map<String, BigDecimal> remainMap = usages.stream()
                .collect(Collectors.toMap(
                        RefUsageWithSummaryDTO::getSourceCode,
                        dto -> Optional.ofNullable(dto.getRemainQuantity()).orElse(BigDecimal.ZERO),
                        BigDecimal::add
                ));

        Set<Long> sourceTransIds = usages.stream()
                .map(RefUsageWithSummaryDTO::getSourceTransId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(sourceTransIds)) {
            return Collections.emptySet();
        }

        Set<String> headerCodesHasNotUsedTrans =
                grTransactionRepo.findGrHeaderCodesHasTransactionNotUsed(
                        context.getCompanyId(),
                        refHeaderCodes,
                        sourceTransIds
                );

        return remainMap.entrySet()
                .stream()
                .filter(entry -> entry.getValue().compareTo(BigDecimal.ZERO) == 0)
                .map(Map.Entry::getKey)
                .filter(code -> !headerCodesHasNotUsedTrans.contains(code))
                .collect(Collectors.toSet());
    }

    private void cancelRefUsageGRPO(RequestContext context, Set<String> codes) {
        if (ObjectUtils.isEmpty(codes)) {
            return;
        }

        List<RefUsageDTO> cancelRefUsages = refUsageRepo.cancelRefUsageGRPO(
                context.getCompanyId(),
                new HashSet<>(codes)
        ).toList();

        if (ObjectUtils.isEmpty(cancelRefUsages)) {
            return;
        }

        Set<Long> itemIds = cancelRefUsages.stream()
                .flatMap(ref -> Stream.of(ref.getSourceItemId(), ref.getTargetItemId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = ObjectUtils.isEmpty(itemIds)
                ? Collections.emptyMap()
                : com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                mdCatalog.itemsWithExchangesByIds(context, itemIds));


        Map<String, RefUsageDTO> restoreMap = new HashMap<>(cancelRefUsages.size());
        Set<String> keys = new HashSet<>(cancelRefUsages.size());

        for (RefUsageDTO ref : cancelRefUsages) {
            ItemDTO item = itemMap.get(ref.getTargetItemId());
            if (ObjectUtils.isEmpty(item)) {
                throw new BusinessException(ValidationCode.ref_usage_validate_not_found_item);
            }
            ref.setSourceItemCode(Optional.ofNullable(itemMap.get(ref.getSourceItemId())).map(ItemDTO::getCode).orElse(null));
            ref.setTargetItemCode(item.getCode());

            Map<String, BigDecimal> exchangeMap = ItemExchangeConversionEngine.convertToAll(item, ref.getUnit(), ref.getQuantity());
            if (ObjectUtils.isEmpty(exchangeMap)) {
                throw new BusinessException(ValidationCode.ref_usage_validate_not_found_item_exchange);
            }

            String baseUnit = item.getUnit();
            BigDecimal baseQuantity = Optional.ofNullable(exchangeMap.get(baseUnit)).orElse(BigDecimal.ZERO);

            ref.setBaseUnit(baseUnit);
            ref.setBaseQuantity(baseQuantity);

            String key = buildRefUsageKey(ref);
            keys.add(key);
            restoreMap.put(key, ref);
        }

        List<RefUsage> refUsages;
        try (Stream<RefUsage> stream = refUsageRepo.findByKeys(context.getCompanyId(), keys)) {
            refUsages = stream.toList();
        }

        if (ObjectUtils.isEmpty(refUsages)) {
            return;
        }

        for (RefUsage ref : refUsages) {
            String key = buildRefUsageKey(ref);
            RefUsageDTO dto = restoreMap.get(key);
            if (ObjectUtils.isEmpty(dto)) {
                continue;
            }

            BigDecimal newQuantity = Optional.ofNullable(ref.getQuantity())
                    .orElse(BigDecimal.ZERO)
                    .subtract(Optional.ofNullable(dto.getQuantity()).orElse(BigDecimal.ZERO));

            BigDecimal newBaseQuantity = Optional.ofNullable(ref.getBaseQuantity())
                    .orElse(BigDecimal.ZERO)
                    .subtract(Optional.ofNullable(dto.getBaseQuantity()).orElse(BigDecimal.ZERO));

            if (newQuantity.compareTo(BigDecimal.ZERO) < 0
                    || newBaseQuantity.compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(ValidationCode.ref_usage_validate_check_value_quantity);
            }

            ref.setQuantity(newQuantity);
            ref.setBaseQuantity(newBaseQuantity);
            ref.setUpdateBy(context.getRequester());
            ref.setModifiedDate(Instant.now());

            if (newQuantity.compareTo(BigDecimal.ZERO) == 0
                    && newBaseQuantity.compareTo(BigDecimal.ZERO) == 0) {
                ref.setStatus(ApplicationConstants.ENTITY_INACTIVE);
            }
        }

        refUsageRepo.saveAll(refUsages);
    }

    private String buildRefUsageKey(RefUsageDTO ref) {
        return StringUtils.buildMultiKey(
                ref.getSourceType(),
                ref.getSourceCode(),
                ref.getSourceTransId(),
                ref.getTargetType(),
                ref.getTargetCode(),
                ref.getTargetTransId()
        );
    }

    private String buildRefUsageKey(RefUsage ref) {
        return StringUtils.buildMultiKey(
                ref.getSourceType(),
                ref.getSourceCode(),
                ref.getSourceTransId(),
                ref.getTargetType(),
                ref.getTargetCode(),
                ref.getTargetTransId()
        );
    }

    private boolean canClose(RefUsageWithSummaryDTO dto) {
        ApplicationConstants.ToleranceType type =
                ApplicationConstants.ToleranceType.getValue(dto.getToleranceType());

        if (type == null) {
            type = ApplicationConstants.ToleranceType.limited;
        }

        BigDecimal sourceQty = Optional.ofNullable(dto.getSourceQuantity())
                .orElse(BigDecimal.ZERO);

        BigDecimal remainQty = Optional.ofNullable(dto.getRemainQuantity())
                .orElse(BigDecimal.ZERO);

        BigDecimal usedQty = sourceQty.subtract(remainQty);

        BigDecimal percent = Optional.ofNullable(dto.getToleranceRate())
                .orElse(BigDecimal.ZERO);

        BigDecimal hundred = BigDecimal.valueOf(100);

        return switch (type) {
            case unlimited -> false;
            // Khong cho vuot
            case limited -> usedQty.compareTo(sourceQty) >= 0;
            // Cho vuot %
            case over_delivery -> {
                BigDecimal factor = BigDecimal.ONE.add(
                        percent.divide(hundred)
                );
                BigDecimal maxAllowed = sourceQty.multiply(factor);
                yield usedQty.compareTo(maxAllowed) >= 0;
            }
            // Cho thieu %
            case missing_delivery -> {
                BigDecimal factor = BigDecimal.ONE.subtract(
                        percent.divide(hundred)
                );
                BigDecimal minAllowed = sourceQty.multiply(factor);
                yield usedQty.compareTo(minAllowed) >= 0;
            }
            default -> usedQty.compareTo(sourceQty) >= 0;
        };
    }

    @Override
    protected String getSourceType() {
        return BusinessType.PO.getValue();
    }

    @Override
    protected String getTargetType() {
        return BusinessType.GR.getValue();
    }

    @Override
    protected List<GrTransactionDTO> loadTargetTransactions(RequestContext context, Long targetId) {
        return grTransactionRepo
                .getGrTransactionDTOsBy(context.getCompanyId(), targetId, Set.of(-1L))
                .toList();
    }

    @Override
    protected List<PoTransactionDTO> loadSourceTransactions(RequestContext context, Set<Long> refIds) {
        return poTransactionRepo
                .getByIds(context.getCompanyId(), refIds)
                .toList();
    }

    @Override
    protected boolean isRefRequiredForEmpty() {
        return true;
    }

    private ImportHandlerFactory<GrHeaderDTO> getImportHandlerFactory() {
        return StaticContextAccessor.getBean(ImportHandlerFactory.class);
    }

    @Transactional
    public ImportResult importData(RequestContext context, ImportRequest<GrHeaderDTO> request) {
        return getImportHandlerFactory().importData(context, request);
    }


    private Set<String> resolveMatchedGrCodes(Long companyId, GrHeaderSearch search) {
        Set<String> poCodes = ObjectUtils.isNotEmpty(search.getPoCodes()) && !search.getPoCodes().contains("#")
                ? search.getPoCodes()
                : (ObjectUtils.isNotEmpty(search.getPoHeaderCodes()) && !search.getPoHeaderCodes().contains("#") ? search.getPoHeaderCodes() : null);
        Set<String> invCodes = search.getInvCodes();
        Set<String> invoiceDocNos = search.getInvoiceDocNos();

        boolean hasPoCodes = ObjectUtils.isNotEmpty(poCodes);
        boolean hasInvCodes = ObjectUtils.isNotEmpty(invCodes) && !invCodes.contains("#");
        boolean hasInvoiceDocNos = ObjectUtils.isNotEmpty(invoiceDocNos) && !invoiceDocNos.contains("#");

        if (!hasPoCodes && !hasInvCodes && !hasInvoiceDocNos) {
            if (ObjectUtils.isNotEmpty(search.getGrHeaderCodes()) && !search.getGrHeaderCodes().contains("#")) {
                return new HashSet<>(search.getGrHeaderCodes());
            }
            return null;
        }

        Set<String> result = null;

        if (hasPoCodes) {
            Set<String> grFromPo = new HashSet<>(refUsageRepo.findGrCodesByPoCodes(companyId, poCodes));
            Set<String> grFromTx = grTransactionRepo.findGrCodesByRefHeaderCodes(companyId, poCodes);
            if (grFromTx != null) {
                grFromPo.addAll(grFromTx);
            }
            result = grFromPo;
        }

        if (hasInvCodes) {
            Set<String> grFromInv = refUsageRepo.findGrCodesByTargetCodes(companyId, "INV-GR", invCodes);
            if (result == null) {
                result = new HashSet<>(grFromInv);
            } else {
                result.retainAll(grFromInv);
            }
        }

        if (hasInvoiceDocNos) {
            Set<String> grFromInvoice = new HashSet<>(refUsageRepo.findGrCodesByTargetCodes(companyId, "INVOICE_AP", invoiceDocNos));
            Set<String> poFromInvoice = refUsageRepo.findPoCodesByInvoiceDocNos(companyId, invoiceDocNos);
            if (!poFromInvoice.isEmpty()) {
                Set<String> grFromPoInvoice = refUsageRepo.findGrCodesByPoCodes(companyId, poFromInvoice);
                grFromInvoice.addAll(grFromPoInvoice);
                Set<String> grFromTxPo = grTransactionRepo.findGrCodesByRefHeaderCodes(companyId, poFromInvoice);
                if (grFromTxPo != null) {
                    grFromInvoice.addAll(grFromTxPo);
                }
            }
            // Lọc qua Phieu nhap kho INV lien quan den Hoa don (GR -> INV -> INVOICE_AP)
            Set<String> invFromInvoice = invRefClient.findInvCodeSetByInvoices(companyId, invoiceDocNos);
            if (!invFromInvoice.isEmpty()) {
                Set<String> grFromInv = refUsageRepo.findGrCodesByTargetCodes(companyId, "INV-GR", invFromInvoice);
                grFromInvoice.addAll(grFromInv);
            }
            if (result == null) {
                result = grFromInvoice;
            } else {
                result.retainAll(grFromInvoice);
            }
        }

        if (ObjectUtils.isNotEmpty(search.getGrHeaderCodes()) && !search.getGrHeaderCodes().contains("#")) {
            if (result == null) {
                result = new HashSet<>(search.getGrHeaderCodes());
            } else {
                result.retainAll(search.getGrHeaderCodes());
            }
        }

        return result != null ? result : Collections.emptySet();
    }

    private void enrichRefCodes(Long companyId, List<GrHeaderDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }
        Set<String> grCodes = list.stream()
                .map(GrHeaderDTO::getCode)
                .filter(code -> code != null && !code.isBlank())
                .collect(Collectors.toSet());
        if (grCodes.isEmpty()) {
            return;
        }

        // 1. Truc tiep tu GR: INV-GR (GR-INV.1) va INVOICE_AP (GR-IV.1)
        List<Object[]> refList = refUsageRepo.findRefCodesByGrCodes(companyId, grCodes);
        Map<String, Set<String>> invMap = new HashMap<>();
        Map<String, Set<String>> invoiceMap = new HashMap<>();

        for (Object[] row : refList) {
            String grCode = (String) row[0];
            String targetType = (String) row[1];
            String targetCode = (String) row[2];
            if (targetCode == null || targetCode.isBlank()) {
                continue;
            }
            if ("INV-GR".equals(targetType)) {
                invMap.computeIfAbsent(grCode, k -> new LinkedHashSet<>()).add(targetCode);
            } else if ("INVOICE_AP".equals(targetType)) {
                invoiceMap.computeIfAbsent(grCode, k -> new LinkedHashSet<>()).add(targetCode);
            }
        }

        // 2. Tim PO cho tung GR (GR-PO.1)
        Map<String, Set<String>> poMap = new HashMap<>();
        Map<String, Set<String>> poToGrMap = new HashMap<>();

        // Tu ref_usage (PO -> GR)
        List<Object[]> grPoRefs = refUsageRepo.findGrAndPoCodesByGrCodes(companyId, grCodes);
        for (Object[] row : grPoRefs) {
            String grCode = (String) row[0];
            String poCode = (String) row[1];
            if (StringUtils.isNotBlank(grCode) && StringUtils.isNotBlank(poCode)) {
                poMap.computeIfAbsent(grCode, k -> new LinkedHashSet<>()).add(poCode);
                poToGrMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(grCode);
            }
        }

        // Fallback tu gr_transaction.ref_header_code
        List<Object[]> txPoRefs = refUsageRepo.findGrAndPoCodesFromTransactions(companyId, grCodes);
        for (Object[] row : txPoRefs) {
            String grCode = (String) row[0];
            String poCode = (String) row[1];
            if (StringUtils.isNotBlank(grCode) && StringUtils.isNotBlank(poCode)) {
                poMap.computeIfAbsent(grCode, k -> new LinkedHashSet<>()).add(poCode);
                poToGrMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(grCode);
            }
        }

        // 3. Tim Hoa don tu PO cha (GR-IV.3)
        Set<String> allPoCodes = poToGrMap.keySet();
        if (!allPoCodes.isEmpty()) {
            List<Object[]> poInvoiceRefs = refUsageRepo.findPoInvoiceRefsByPoCodes(companyId, allPoCodes);
            for (Object[] row : poInvoiceRefs) {
                String poCode = (String) row[0];
                String invDocNo = (String) row[1];
                if (StringUtils.isNotBlank(poCode) && StringUtils.isNotBlank(invDocNo)) {
                    Set<String> relatedGrs = poToGrMap.get(poCode);
                    if (relatedGrs != null) {
                        for (String grCode : relatedGrs) {
                            invoiceMap.computeIfAbsent(grCode, k -> new LinkedHashSet<>()).add(invDocNo);
                        }
                    }
                }
            }
        }

        // 4. Tim Hoa don tu cac Phieu nhap kho INV lien quan (GR-IV.2) qua scm-inv-service
        Set<String> allInvCodes = invMap.values().stream()
                .flatMap(Set::stream)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toSet());
        if (!allInvCodes.isEmpty()) {
            Map<String, List<String>> invToInvoices = invRefClient.findInvoicesByInvCodes(companyId, allInvCodes);
            if (invToInvoices != null && !invToInvoices.isEmpty()) {
                for (Map.Entry<String, Set<String>> entry : invMap.entrySet()) {
                    String grCode = entry.getKey();
                    for (String invCode : entry.getValue()) {
                        List<String> invDocNos = invToInvoices.get(invCode);
                        if (invDocNos != null) {
                            for (String docNo : invDocNos) {
                                if (StringUtils.isNotBlank(docNo)) {
                                    invoiceMap.computeIfAbsent(grCode, k -> new LinkedHashSet<>()).add(docNo);
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Gan vao DTO
        for (GrHeaderDTO dto : list) {
            if (dto.getCode() == null) continue;

            Set<String> pos = poMap.get(dto.getCode());
            dto.setPoCodes(pos != null && !pos.isEmpty() ? new ArrayList<>(pos) : null);

            Set<String> invs = invMap.get(dto.getCode());
            dto.setInvCodes(invs != null && !invs.isEmpty() ? new ArrayList<>(invs) : null);

            Set<String> invoices = invoiceMap.get(dto.getCode());
            dto.setInvoiceDocNos(invoices != null && !invoices.isEmpty() ? new ArrayList<>(invoices) : null);
        }
    }

    private void enrichVendorNames(RequestContext context, List<GrHeaderDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }
        Set<String> vendorCodes = list.stream()
                .map(GrHeaderDTO::getVendorCode)
                .filter(code -> code != null && !code.isBlank() && !"#".equals(code.trim()))
                .collect(Collectors.toSet());
        if (vendorCodes.isEmpty()) {
            return;
        }
        try {
            Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, vendorCodes);
            if (ObjectUtils.isNotEmpty(vendorMap)) {
                for (GrHeaderDTO dto : list) {
                    if (dto.getVendorCode() != null) {
                        VendorDTO vendor = vendorMap.get(dto.getVendorCode());
                        if (vendor != null) {
                            String name = StringUtils.isNotBlank(vendor.getNameViPri())
                                    ? vendor.getNameViPri()
                                    : vendor.getNameViAlt();
                            dto.setVendorName(name);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("---> GrHeaderService.enrichVendorNames() FAILED: {}", e.getMessage(), e);
        }
    }


    @Transactional(readOnly = true)
    public List<String> suggestCodes(RequestContext context, String type, String keyword, int limit) {
        final Long cid = context.getCompanyId();
        final String kw = (keyword == null || keyword.isBlank()) ? "#" : keyword.trim();
        final int safeLimit = Math.max(1, Math.min(limit <= 0 ? 20 : limit, 100));
        final Pageable pageable = PageRequest.of(0, safeLimit);

        if ("PO".equalsIgnoreCase(type)) {
            return refUsageRepo.suggestPoCodesForGr(cid, kw, pageable);
        } else if ("INV".equalsIgnoreCase(type) || "INV-GR".equalsIgnoreCase(type)) {
            return refUsageRepo.suggestInvCodesForGr(cid, kw, pageable);
        } else if ("INVOICE".equalsIgnoreCase(type) || "INVOICE_AP".equalsIgnoreCase(type)) {
            return refUsageRepo.suggestInvoiceDocNosForGr(cid, kw, pageable);
        }
        return Collections.emptyList();
    }
}
