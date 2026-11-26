package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.PurchasingIdentityResolver;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.*;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.dto.request.PoRequest;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.response.PoResponse;
import com.xdp.po.dto.search.PoHeaderSearch;
import com.xdp.po.factory.PoHeaderExtensionFactory;
import com.xdp.po.handler.import_data.ImportHandlerFactory;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.handler.notice.NoticeFactory;
import com.xdp.po.handler.notice.NoticeRequest;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.integration.SapPoProcess;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.provider.IPoHeaderExtension;
import com.xdp.po.repository.*;
import com.xdp.po.service.base.BaseRefUsageService;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.service.support.WorkflowTxService;
import com.xdp.po.utils.*;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.po.utils.ApplicationConstants.ItemType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.scm_po.sdk.dto.PoOpenSupplyDTO;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.STATUS_APPROVED;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PoHeaderService
        extends BaseRefUsageService<PrTransactionDTO, PoTransactionDTO>
        implements IBaseHeaderService<PoHeaderDTO, PoHeaderSearch> {

    final PrHeaderRepo prHeaderRepo;

    final PurchasingIdentityResolver purchasingIdentities;

    final PoHeaderRepo poHeaderRepo;

    final com.xdp.po.integration.InvRefClient invRefClient;

    /**
     * Danh sách đơn mua rút gọn cho ô chọn nguồn của Jobfile (luồng MUA).
     *
     * <p>Đối xứng với {@code SoHeaderService.listBrief} bên so-service-v3. Trả DTO gọn thay vì
     * nguyên PoHeader: ô chọn chỉ hiển thị mã, tên, nhà cung cấp, ngày và tiền.
     */
    @Transactional(readOnly = true)
    public List<PoForJobfileDto> listForJobfile(RequestContext ctx, List<Integer> statuses) {
        return poHeaderRepo.findForJobfile(ctx.getCompanyId(), statuses).stream()
                .map(h -> PoForJobfileDto.builder()
                        .id(h.getId())
                        .code(h.getCode())
                        .name(h.getName())
                        .supplier(h.getSupplier())
                        .contractNo(h.getContractNo())
                        .contractId(h.getContractId())
                        .currency(h.getCurrency())
                        .orderDate(h.getOrderDate())
                        .deliveryDate(h.getDeliveryDate())
                        .totalAmountAfterTax(h.getTotalAmountAfterTax())
                        .status(h.getStatus())
                        .createDate(h.getCreateDate())
                        .build())
                .toList();
    }

    /**
     * Một đơn mua ở dạng rút gọn — jobfile-service gọi S2S để kiểm trạng thái trước khi tạo hồ sơ.
     *
     * <p>Không trả nguyên PoHeader: bên gọi chỉ cần biết đơn còn sống, trạng thái nào và neo hợp
     * đồng nào.
     */
    @Transactional(readOnly = true)
    public PoForJobfileDto rawForJobfile(RequestContext ctx, Long id) {
        return poHeaderRepo.findByCompanyIdAndId(ctx.getCompanyId(), id)
                .map(h -> PoForJobfileDto.builder()
                        .id(h.getId()).code(h.getCode()).name(h.getName())
                        .supplier(h.getSupplier())
                        .contractNo(h.getContractNo()).contractId(h.getContractId())
                        .currency(h.getCurrency()).orderDate(h.getOrderDate())
                        .totalAmountAfterTax(h.getTotalAmountAfterTax())
                        .status(h.getStatus()).createDate(h.getCreateDate())
                        .build())
                .orElse(null);
    }

    final PoTransactionRepo poTransactionRepo;
    final GrTransactionRepo grTransactionRepo;
    final PrTransactionRepo prTransactionRepo;
    final PriceListHeaderRepo priceListHeaderRepo;
    final RefUsageRepo refUsageRepo;
    final RefUsagePoService refUsagePoService;
    final WorkflowTxService workflowTxService;

    final LogSyncDataService logSyncDataService;
    final SupportService supportService;
    final ItemPriceBankService itemPriceBankService;
    final UserService userService;
    final WorkflowService workflowService;

    final SapPoProcess sapPoProcess;   // CRM→SAP PO push (publishes on approval)
    final WorkflowApi workflowApi;
    final PoHeaderExtensionFactory poHeaderExtFactory;
    final EntityReferenceResolver entityReferenceResolver;
    final PoPrAmountUsageService poPrAmountUsageService;
    final MdPoCatalog mdCatalog;

    protected TransactionProcessor getTransactionProcessor() {
        return StaticContextAccessor.getBean(TransactionProcessor.class);
    }

    // ref_usage (source_type='PR', target_type='PO') KHONG con duoc dung de khong che/theo doi PR-PO
    // nua - da chuyen sang po_pr_amount_usage (theo doi ca quantity lan amount, xem
    // PoPrAmountUsageService, PoPrToleranceValidationService, PrHeaderRepo/PrTransactionRepo).
    // Override 2 ham nay thanh no-op de tat toan bo nhanh ghi/doc ref_usage cho PR-PO ma khong phai
    // sua tung diem goi handleRefUsage(...)/handleRefUsageWithData(...) rai rac trong file nay.
    // KHONG anh huong nhanh PO-GR (GrHeaderService la 1 class BaseRefUsageService khac, doc lap).
    @Override
    public Map<Long, List<InfoMessageDTO>> handleRefUsage(
            RequestContext context, String transType, String targetCode, Long targetId,
            ActionType actionType, boolean showError
    ) {
        // return super.handleRefUsage(context, transType, targetCode, targetId, actionType, showError);
        return new HashMap<>();
    }

    @Override
    public Map<Long, List<InfoMessageDTO>> handleRefUsageWithData(
            RequestContext context, boolean showError, String targetCode,
            List<PrTransactionDTO> sourceTransactions, List<PoTransactionDTO> targetTransactions,
            ActionType actionType
    ) {
        // return super.handleRefUsageWithData(context, showError, targetCode, sourceTransactions, targetTransactions, actionType);
        return new HashMap<>();
    }

    protected PoTransactionService getPoTransactionService() {
        return StaticContextAccessor.getBean(PoTransactionService.class);
    }

    protected FmHandlerRegistry getFmHandlerRegistry() {
        return StaticContextAccessor.getBean(FmHandlerRegistry.class);
    }

    private NoticeFactory getNoticeFactory() {
        return StaticContextAccessor.getBean(NoticeFactory.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PoHeaderDTO> getList(RequestContext context, PoHeaderSearch search) {
        List<PoHeaderDTO> DTOs = poHeaderRepo.getList(
                        context.getCompanyId(), search.getKeyword(),
                        search.getSupplier(), search.getStatus(), search.isRemainingStock()
                )
                .toList();
        refUsagePoService.enrichPoHeaders(context, DTOs);
        return DTOs;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PoHeaderDTO> export(RequestContext context, PoHeaderSearch search) {
        final Long cid = context.getCompanyId();
        final String uid = context.getRequester();

        List<PoHeaderDTO> headers;
        Set<Long> headerIds = search.getIds();

        if (ObjectUtils.isNotEmpty(headerIds)) {
            headers = poHeaderRepo.getByIds(cid, headerIds, -1).toList();
        } else {
            Set<String> matchedPoCodes = resolveMatchedPoCodes(cid, search);
            if (matchedPoCodes != null && matchedPoCodes.isEmpty()) {
                return Collections.emptyList();
            }
            Set<String> poCodes = (matchedPoCodes == null) ? Set.of("#") : matchedPoCodes;

            if (search.getStatusWork() == -1) {
                headers = poHeaderRepo.listAll(purchasingIdentities.groupAccess(context),
                        cid, uid,
                        search.getKeyword(), search.getTypes(),
                        search.getTransCodes(), search.getSuppliers(),
                        search.getCode(), search.getName(), search.getOrderStatus(),
                        search.getCreators(), search.getStatuses(),
                        poCodes
                ).toList();
            } else {
                headers = poHeaderRepo.listWithTask(
                        cid, uid,
                        search.getKeyword(), search.getTypes(),
                        search.getTransCodes(), search.getSuppliers(),
                        search.getCode(), search.getName(), search.getOrderStatus(),
                        search.getCreators(), search.getStatuses(), search.getStatusWork(),
                        poCodes
                ).toList();
            }

            headerIds = headers.stream()
                    .map(PoHeaderDTO::getId)
                    .collect(Collectors.toSet());
        }

        if (ObjectUtils.isEmpty(headerIds)) {
            return headers;
        }

        try {
            // Thong tin User
            Set<String> userIds = headers.stream()
                    .flatMap(h -> Stream.of(h.getCreateBy(), h.getUpdateBy()))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            Map<String, Map<String, Object>> userInfoMap =
                    userService.getUserInfo(context.getCompanyId(), userIds);

            headers.forEach(header -> {
                Map<String, Object> createUser = userInfoMap.get(header.getCreateBy());
                header.setCreateByName(
                        MapUtils.getString(createUser, "fullName", header.getCreateBy())
                );

                Map<String, Object> updateUser = userInfoMap.get(header.getUpdateBy());
                header.setUpdateByName(
                        MapUtils.getString(updateUser, "fullName", header.getUpdateBy())
                );
            });
        } catch (Exception e) {
            log.error("---> PoHeaderService.export() ---> Get User Info Failed: {}", e.getMessage(), e);
        }

        // Lay du lieu va convert
        List<PoTransactionDTO> transactionDTOs = poTransactionRepo.findByHeaderIds(cid, headerIds).toList();
        getPoTransactionService().processBindData(context, transactionDTOs, false);

        // Lay transaction theo headerId
        Map<Long, List<PoTransactionDTO>> transactionByHeaderId = transactionDTOs
                .stream()
                .collect(Collectors.groupingBy(PoTransactionDTO::getHeaderId));

        // Gan transaction vao header
        headers.forEach(h -> h.setTransactions(transactionByHeaderId.getOrDefault(h.getId(), Collections.emptyList())));
        return headers;
    }

    @Override
    @Transactional(readOnly = true)
    public PoHeaderDTO getById(RequestContext context, Long id) {
        PoHeaderDTO dto = poHeaderRepo.getById(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeaderDTO.class, id));
        poHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .ifPresent(h -> {
                    dto.setSoIds(h.getSoIds());
                    dto.setSoCodes(h.getSoCodes());
                });
        dto.buildConfigWorkflow();
        refUsagePoService.enrichPoHeaders(context, List.of(dto));
        Map<String, Object> extData = poHeaderExtFactory.get(context.getCompanyId()).loadExtraFields(context, id);
        if (!extData.isEmpty()) {
            dto.setExtData(extData);
        }
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public PoHeaderDTO getByCode(RequestContext context, String code) {
        PoHeaderDTO dto = poHeaderRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(PoHeaderDTO.class, code));
        poHeaderRepo.findByCompanyIdAndCode(context.getCompanyId(), code)
                .ifPresent(h -> {
                    dto.setSoIds(h.getSoIds());
                    dto.setSoCodes(h.getSoCodes());
                });
        refUsagePoService.enrichPoHeaders(context, List.of(dto));
        enrichPoRefCodes(context.getCompanyId(), List.of(dto));
        return dto;
    }

    @Override
    public TaskCountResponse countTask(RequestContext context) {
        return poHeaderRepo.countTaskSummary(purchasingIdentities.groupAccess(context), context.getCompanyId(), context.getRequester());
    }

    @Transactional(readOnly = true)
    public Page<PoHeaderDTO> search(RequestContext context, PoHeaderSearch search, Pageable pageable) {
        Set<String> matchedPoCodes = resolveMatchedPoCodes(context.getCompanyId(), search);
        if (matchedPoCodes != null && matchedPoCodes.isEmpty()) {
            return Page.empty(pageable);
        }
        Set<String> poCodes = (matchedPoCodes == null) ? Set.of("#") : matchedPoCodes;

        Page<PoHeaderDTO> page;
        if (search.getStatusWork() == -1) {
            page = poHeaderRepo.searchAll(purchasingIdentities.groupAccess(context),
                    context.getCompanyId(),
                    context.getRequester(),
                    search.getKeyword(),
                    search.getTypes(),
                    search.getTransCodes(),
                    search.getSuppliers(),
                    search.getCode(),
                    search.getName(),
                    search.getOrderStatus(),
                    search.getCreators(),
                    search.getStatuses(),
                    poCodes,
                    pageable
            );
        } else {
            page = poHeaderRepo.searchWithTask(
                    context.getCompanyId(),
                    context.getRequester(),
                    search.getKeyword(),
                    search.getTypes(),
                    search.getTransCodes(),
                    search.getSuppliers(),
                    search.getCode(),
                    search.getName(),
                    search.getOrderStatus(),
                    search.getCreators(),
                    search.getStatuses(),
                    search.getStatusWork(),
                    poCodes,
                    pageable
            );
        }

        // TASK-007946 — đổ extData (vd purchaserId) cho trang danh sách PO — Core: no-op (map rỗng).
        if (page.hasContent()) {
            java.util.Set<Long> headerIds = page.getContent().stream()
                    .map(PoHeaderDTO::getId)
                    .collect(java.util.stream.Collectors.toSet());
            Map<Long, Map<String, Object>> extDataByHeaderId =
                    poHeaderExtFactory.get(context.getCompanyId()).loadExtraFieldsBatch(context, headerIds);
            if (!extDataByHeaderId.isEmpty()) {
                page.getContent().forEach(dto -> {
                    Map<String, Object> extData = extDataByHeaderId.get(dto.getId());
                    if (extData != null) {
                        dto.setExtData(extData);
                    }
                });
            }
        }

        refUsagePoService.enrichPoHeaders(context, page.getContent());
        enrichPoRefCodes(context.getCompanyId(), page.getContent());
        return page;
    }

    @Transactional(readOnly = true)
    public Page<PoHeader> searchForRef(
            RequestContext context, String keyword, String siteCode,
            String supplier, String orderStatus, boolean remainingStock, Pageable pageable
    ) {
        Long siteId = entityReferenceResolver.resolveSiteFilterId(context, siteCode, -1L);
        return searchForRefBySiteId(context, keyword, siteId, supplier, orderStatus, remainingStock, pageable);
    }

    @Transactional(readOnly = true)
    public Page<PoHeader> searchForRef(RequestContext context, PoHeaderSearch search, Pageable pageable) {
        // API V2 nhận cả code và ID; dùng cùng quy tắc ưu tiên code của các search khác.
        Long siteId = entityReferenceResolver.resolveSiteFilterId(context, search.getSiteCode(), search.getSiteId());
        return searchForRefBySiteId(context, search.getKeyword(), siteId, search.getSupplier(),
                search.getOrderStatus(), search.isRemainingStock(), pageable);
    }

    private Page<PoHeader> searchForRefBySiteId(RequestContext context, String keyword, Long siteId,
                                                String supplier, String orderStatus, boolean remainingStock,
                                                Pageable pageable) {
        keyword = StringUtils.isNotBlank(keyword) ? keyword : "#";
        supplier = StringUtils.isNotBlank(supplier) ? supplier : "#";
        orderStatus = StringUtils.isNotBlank(orderStatus) ? orderStatus : "#";

        PurchasingIdentityResolver.Access access = purchasingIdentities.groupAccess(context);

        // Xu ly de lay thong tin du lieu Item
        List<ViewHeaderItemDTO> headerItems;
        try (Stream<ViewHeaderItemDTO> rows = poHeaderRepo.getViewHeaderItemDTOs(
                access, context.getCompanyId(), context.getRequester(), keyword, siteId, supplier, orderStatus)) {
            headerItems = rows.toList();
        }

        // Lay du lieu la Hang hoa vat tu
        Set<Long> itemIds = headerItems.stream().map(ViewHeaderItemDTO::getItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, ItemDTO> itemDTOs = entityReferenceResolver.getItemsMapByIds(context, itemIds);
        Set<Long> filterItemIds = itemDTOs.values().stream()
                .filter(o -> ApplicationConstants.ItemType.item.getValue().equalsIgnoreCase(o.getItemType())
                        || ApplicationConstants.ItemType.semi_finished.getValue().equalsIgnoreCase(o.getItemType())
                        || ApplicationConstants.ItemType.raw_material.getValue().equalsIgnoreCase(o.getItemType())
                        || ApplicationConstants.ItemType.finished_goods.getValue().equalsIgnoreCase(o.getItemType())
                        || ApplicationConstants.ItemType.tools_equipment.getValue().equalsIgnoreCase(o.getItemType())
                )
                .map(ItemDTO::getId)
                .collect(Collectors.toSet());

        Set<Long> ignoreTransIds = headerItems.stream()
                .filter(o -> !filterItemIds.contains(o.getItemId()))
                .map(ViewHeaderItemDTO::getTransactionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(ignoreTransIds)) {
            ignoreTransIds = new HashSet<>(Set.of(-1L));
        }

        return poHeaderRepo.searchForRef(access,
                context.getCompanyId(),
                context.getRequester(),
                keyword,
                siteId,
                supplier,
                orderStatus,
                remainingStock,
                ignoreTransIds,
                pageable
        );
    }

    @Transactional
    public Page<PoHeaderDTO> getPoHeadersForReqGr(RequestContext context, PoHeaderSearch search, Pageable pageable) {
        String keyword = search != null ? search.getKeyword() : "#";
        Set<String> suppliers = search != null ? search.getSuppliers() : null;
        Set<String> poHeaderCodes = search != null ? search.getPoHeaderCodes() : null;
        Set<String> cleanSuppliers = ObjectUtils.isEmpty(suppliers) ? Set.of("#") : suppliers;
        Set<String> cleanPoHeaderCodes = ObjectUtils.isEmpty(poHeaderCodes) ? Set.of("#") : poHeaderCodes;

        List<PoHeaderDTO> candidates = poHeaderRepo.findPoHeadersForReqGr(
                context.getCompanyId(), keyword, cleanSuppliers, cleanPoHeaderCodes, Pageable.unpaged()
        ).getContent();
        if (candidates.isEmpty()) {
            return pageable.isUnpaged()
                    ? new PageImpl<>(List.of())
                    : new PageImpl<>(List.of(), pageable, 0);
        }

        Set<Long> headerIds = candidates.stream()
                .map(PoHeaderDTO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<PoTransactionDTO> transactions = headerIds.isEmpty()
                ? List.of()
                : poTransactionRepo.findPoTransactionsForReqGrByHeaderIds(context.getCompanyId(), headerIds);
        Set<Long> remainingTransactionIds =
                refUsagePoService.applyPoReqGrRemaining(context, transactions);
        Set<Long> remainingHeaderIds = transactions.stream()
                .filter(transaction -> remainingTransactionIds.contains(transaction.getId()))
                .map(PoTransactionDTO::getHeaderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<PoHeaderDTO> remainingHeaders = candidates.stream()
                .filter(header -> remainingHeaderIds.contains(header.getId()))
                .toList();

        if (pageable.isUnpaged()) {
            return new PageImpl<>(remainingHeaders);
        }
        int from = Math.min((int) pageable.getOffset(), remainingHeaders.size());
        int to = Math.min(from + pageable.getPageSize(), remainingHeaders.size());
        return new PageImpl<>(remainingHeaders.subList(from, to), pageable, remainingHeaders.size());
    }

    @Transactional(readOnly = true)
    public List<PoHeaderDTO> getPoHeadersForReqGr(RequestContext context, Set<String> suppliers, Set<String> poHeaderCodes) {
        PoHeaderSearch search = new PoHeaderSearch();
        search.setSuppliers(suppliers);
        search.setPoHeaderCodes(poHeaderCodes);
        return getPoHeadersForReqGr(context, search, Pageable.unpaged()).getContent();
    }

    @Transactional
    public List<PoTransactionDTO> getPoTransactionsForReqGr(RequestContext context, Long headerId, PoHeaderSearch search, Pageable pageable) {
        boolean remainingOnly = search == null
                || search.getRemainingOnly() == null
                || search.isRemainingOnly();
        List<PoTransactionDTO> list = poTransactionRepo.findPoTransactionsForReqGr(
                context.getCompanyId(), headerId
        );
        Set<Long> remainingIds = refUsagePoService.applyPoReqGrRemaining(context, list);
        List<PoTransactionDTO> result = remainingOnly
                ? list.stream().filter(row -> remainingIds.contains(row.getId())).toList()
                : list;
        entityReferenceResolver.resolvePoTransactions(context, result);
        return result;
    }

    @Transactional(readOnly = true)
    public List<PoHeaderDTO> getListBy(RequestContext context, PoHeaderSearch search) {
        Set<String> prHeaderCodes = ObjectUtils.isEmpty(search.getPrHeaderCodes()) ? Set.of("#") : search.getPrHeaderCodes();
        Set<String> poHeaderCodes = ObjectUtils.isEmpty(search.getPoHeaderCodes()) ? Set.of("#") : search.getPoHeaderCodes();

        List<PoTransactionDTO> list = poTransactionRepo.getListBy(
                context.getCompanyId(),
                search.getSuppliers(),
                prHeaderCodes,
                poHeaderCodes,
                search.getFromOrderDate(),
                search.getToOrderDate(),
                search.isRemainingStock(),
                STATUS_APPROVED
        ).toList();

        if (list.isEmpty()) {
            return Collections.emptyList();
        }

        // Lay thong tin hang hoa
        Set<Long> itemIds = list.stream().map(PoTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (itemIds.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, ItemDTO> itemDTOByMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                mdCatalog.itemsByIds(context, itemIds));
        List<PoTransactionDTO> filteredList = list.stream()
                .filter(o -> {
                    ItemDTO item = itemDTOByMap.get(o.getItemId());
                    return ObjectUtils.isNotEmpty(item) && ItemType.isAssetOrService(item.getItemType());
                })
                .toList();

        // Gom nhom theo poHeaderCode
        Map<Long, List<PoTransactionDTO>> grouped = filteredList.stream()
                .collect(Collectors.groupingBy(
                        PoTransactionDTO::getHeaderId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<PoHeaderDTO> headers;
        try (Stream<PoHeaderDTO> headerStream = poHeaderRepo.getByIds(context.getCompanyId(), grouped.keySet(), STATUS_APPROVED)) {
            headers = headerStream
                .peek(header -> {
                    List<PoTransactionDTO> transactions = grouped.getOrDefault(header.getId(), Collections.emptyList());
                    header.setTransactions(transactions);
                })
                .toList();
        }
        refUsagePoService.enrichPoHeaders(context, headers);
        return headers;
    }

    @Transactional
    public PoHeader create(RequestContext context, PoHeaderDTO dto) {
        dto.normalizeReceivingTolerance();
        validate(context, dto);
        dto.setCode(generateCode(context, dto));
        PoHeader entity = PoHeader.create(context, dto);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getOrderDate());

        return poHeaderRepo.save(entity);
    }

    @Transactional
    public PoHeader update(RequestContext context, Long id, PoHeaderDTO dto) {
        PoHeader entity = findById(context, id);
        dto.normalizeReceivingTolerance();
        validate(context, dto, entity);
        entity.update(context, dto);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getOrderDate());

        return poHeaderRepo.save(entity);
    }

    @Transactional
    public PoResponse createV2(RequestContext context, PoRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getHeader())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        PoHeaderDTO dto = request.getHeader();
        dto.init(context);
        dto.setCode(generateCode(context, dto));
        dto.normalizeReceivingTolerance();

        validate(context, dto);

        IPoHeaderExtension ext = poHeaderExtFactory.get(context.getCompanyId());
        Map<String, Object> extData = dto.getExtData() != null ? dto.getExtData() : Map.of();
        ext.validate(context, dto.getId(), dto.getType(), extData);

        Map<Long, List<InfoMessageDTO>> infoMessages = getTransactionProcessor().process(
                context,
                ApplicationConstants.BusinessType.PO.getValue(),
                dto,
                request.getItem()
        );

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            return new PoResponse().buildInfoResponse(dto, infoMessages);
        }

        ext.afterSave(context, dto.getId(), extData);

        PoHeaderDTO reloaded = getById(context, dto.getId());
        if (reloaded != null) {
            dto = reloaded;
        }

        return new PoResponse().buildInfoResponse(dto, infoMessages);
    }

    @Transactional
    public PoResponse updateV2(RequestContext context, Long id, PoRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getHeader())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        PoHeaderDTO exists = getById(context, id);
        PoHeaderDTO dto = request.getHeader();

        dto.normalizeReceivingTolerance();
        validate(context, dto, exists);
        boolean receivingToleranceChanged =
                !Objects.equals(exists.getToleranceType(), dto.getToleranceType())
                        || !equalsByValue(exists.getToleranceRate(), dto.getToleranceRate());
        exists.update(context, dto);
        exists.setReceivingToleranceChanged(receivingToleranceChanged);

        IPoHeaderExtension ext = poHeaderExtFactory.get(context.getCompanyId());
        Map<String, Object> extData = dto.getExtData() != null ? dto.getExtData() : Map.of();
        ext.validate(context, id, dto.getType(), extData);

        Map<Long, List<InfoMessageDTO>> infoMessages = getTransactionProcessor().process(
                context,
                ApplicationConstants.BusinessType.PO.getValue(),
                exists,
                request.getItem()
        );

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            return new PoResponse().buildInfoResponse(exists, infoMessages);
        }

        ext.afterSave(context, id, extData);

        PoHeaderDTO reloaded = getById(context, id);
        if (reloaded != null) {
            exists = reloaded;
        }

        return new PoResponse().buildInfoResponse(exists, infoMessages);
    }

    private boolean equalsByValue(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    @Transactional
    public Map<String, Object> adjustReceivingTolerance(
            RequestContext context,
            Long id,
            String toleranceType,
            BigDecimal toleranceRate
    ) {
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));
        validateSupportToleranceStatus(entity.getStatus());

        ApplicationConstants.ToleranceType type = ApplicationConstants.ToleranceType.fromValue(toleranceType);
        type.validatePercent(toleranceRate);
        BigDecimal normalizedRate = Set.of(
                ApplicationConstants.ToleranceType.limited,
                ApplicationConstants.ToleranceType.unlimited
        ).contains(type) ? null : toleranceRate;

        entity.setToleranceType(type.getValue());
        entity.setToleranceRate(normalizedRate);
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());
        poHeaderRepo.save(entity);

        List<PoTransaction> transactions;
        try (Stream<PoTransaction> stream = poTransactionRepo.findByCompanyIdAndHeaderId(
                context.getCompanyId(), entity.getId()
        )) {
            transactions = stream.toList();
        }

        for (PoTransaction transaction : transactions) {
            BigDecimal maxQuantity = PoTransactionDTO.calculateMaxQuantity(
                    transaction.getQuantity(), type.getValue(), normalizedRate
            );
            Map<String, Object> toleranceConfig = new HashMap<>();
            toleranceConfig.put("type", type.getValue());
            toleranceConfig.put("rate", normalizedRate);
            toleranceConfig.put("maxQuantity", maxQuantity);
            transaction.setData(MapUtils.putNestedMap(
                    transaction.getData(), "toleranceConfig", toleranceConfig
            ));
            transaction.setModifiedDate(context.getRequestTime());
            transaction.setUpdateBy(context.getRequester());
        }
        poTransactionRepo.saveAll(transactions);

        log.info(
                "---> PoHeaderService.adjustReceivingTolerance() ---> Updated [companyId={}, requester={}, id={}, toleranceType={}, toleranceRate={}, transactionCount={}]",
                context.getCompanyId(), context.getRequester(), id, type.getValue(), normalizedRate, transactions.size()
        );
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", id);
        response.put("type", ApplicationConstants.WorkflowRootType.PO.name());
        response.put("toleranceType", type.getValue());
        response.put("toleranceRate", normalizedRate);
        response.put("transactionCount", transactions.size());
        return response;
    }

    @Transactional
    public PoHeader changeStatus(RequestContext context, Long id, Integer status) {
        PoHeader entity = findById(context, id);
        entity.changeStatus(context, status);
        PoHeader saved = poHeaderRepo.save(entity);
        if (STATUS_APPROVED.equals(status)) {     // CRM→SAP: publish the PO to the SAP connector on approval
            sapPoProcess.syncOnApproval(context, saved);
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public PoHeader findById(RequestContext context, Long id) {
        return poHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));
    }

    @Transactional(readOnly = true)
    public List<PoHeader> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<PoHeader> stream = poHeaderRepo.findByCompanyIdAndIdIn(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    /*@Transactional
    public void calculateTotalAmount(RequestContext context, PoHeader header, Set<Long> ignoreTransactionIds) {
        if (ObjectUtils.isEmpty(header)) {
            return;
        }

        BigDecimal totalAmount = poTransactionRepo
                .getPoTransactionBy(context.getCompanyId(), header.getId(), ignoreTransactionIds)
                .map(PoTransaction::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        header.setTotalAmount(totalAmount);
        header.setBaseAmount(totalAmount.multiply(new BigDecimal(header.getExchangeRate().toString())));
        poHeaderRepo.save(header);
    }*/

    @Transactional
    public PoHeader clone(RequestContext context, Long id) {
        PoHeader entity = findById(context, id);

        // Clone du lieu Header
        PoHeader cloneHeader = PoHeader.clone(context, entity);
        cloneHeader.setCode(generateCode(context, null));

        // Clone du lieu transaction
        List<PoTransaction> cloneTransactions =
                poTransactionRepo.findByCompanyIdAndHeaderId(context.getCompanyId(), id)
                        .map(transaction -> PoTransaction.clone(context, cloneHeader, transaction))
                        .toList();

        // Tong tien
        BigDecimal totalAmount = cloneTransactions.stream()
                .map(PoTransaction::getTotalAmountAfterTax)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Gan tien cho Header
        cloneHeader.setTotalAmount(totalAmount);

        // Luu du lieu
        poHeaderRepo.save(cloneHeader);
        if (ObjectUtils.isNotEmpty(cloneTransactions)) {
            poTransactionRepo.saveAll(cloneTransactions);
        }

        return cloneHeader;
    }

    @Transactional
    public PoHeader closeData(RequestContext context, Long id) {
        PoHeader entity = poHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));

        // Validate
        ValidateUtils.validateStatusClose(BusinessType.PO.getValue(), entity.getOrderStatus(), entity.getStatus());

        try {
            getFmHandlerRegistry().closeData(context, BusinessType.PO.getValue(), entity.getCode());
        } catch (Exception e) {
            log.error("--- PoHeaderService.closeData() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(ApplicationConstants.ValidationCode.error_fm_service, e.getMessage());
        }

        // Update state sau khi close
        entity.updateRequestStatus(context);
        poHeaderRepo.save(entity);

        return entity;
    }

    @Transactional
    public FMResponse checkDataFM(RequestContext context, Long id) {
        return getFmHandlerRegistry().checkData(context, BusinessType.PO.getValue(), id);
    }

   /* @Transactional
    public FMResponse startRequest(RequestContext context, Long id) {
        int processStatus = ApplicationConstants.STATUS_PENDING;

        // 1. Lay entity
        PoHeader entity = poHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));

        // 2. Check period
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getOrderDate());

        // 3. Validate
        ValidateUtils.validateStatus(entity.getStatus());

        // Danh sach giao dich
        List<PoTransaction> poTransactions = poTransactionRepo
                .findByCompanyIdAndHeaderId(context.getCompanyId(), id).toList();

        if (ObjectUtils.isEmpty(poTransactions)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_transaction);
        }

        Set<String> refHeaderCodes = poTransactions.stream()
                .map(PoTransaction::getRefHeaderCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // Validate Nha cung cap
        if (ObjectUtils.isEmpty(entity.getSupplier())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_supplier);
        }

        FMResponse fmResponse;

        // Flags de rollback
        boolean fmCreated = false;
        boolean refUsageCreated = false;
        boolean workflowStarted = false;

        try {
            // 5.1 SAVE RefUsage (commit ngay ---> Vi dung connection jdbc)
            handleRefUsage(context, entity.getTransType(), entity.getCode(), entity.getId(), BaseRefUsageService.ActionType.SAVE, false);
            refUsageCreated = true;

            // 5.2 FM createData (commit ngay ---> Vi goi sang service khac va luu)
            fmResponse = getFmHandlerRegistry().createData(
                    context,
                    BusinessType.PO.getValue(),
                    id,
                    processStatus
            );
            fmCreated = true;

            // 5.3 Gui Workflow (Co the fail)
            String entityName = StringUtils.toEntityName(PoHeader.class);
            Map<String, Object> variables = MapUtils.processMapperData(JsonObject.mapFrom(entity).getMap());
            workflowService.startRequest(
                    context,
                    entity.getId(),
                    entityName,
                    ApplicationConstants.WorkflowRootType.PO.name(),
                    entity.getName(),
                    variables
            );
            workflowStarted = true;

            // 6. Update status
            entity.setStatus(processStatus);
            poHeaderRepo.save(entity);

            // 7. Update status PR
            int countUpdateStatus = prHeaderRepo.updateRequestStatusPartialByRefUsage(context.getCompanyId(), entity.getCode());
            log.warn("---> PoHeaderService.startRequest() ---> Count Update Status PR: {}", countUpdateStatus);

            if (ObjectUtils.isNotEmpty(refHeaderCodes)) {
                // 8. Update Remain
                int countUpdateRemain = poTransactionRepo.updateUsedRemainQtyAtTime(context.getCompanyId(), refHeaderCodes);
                log.warn(
                        "---> PoHeaderService.startRequest() ---> Update Remain Count: {}, by HeaderCodes: {}",
                        countUpdateRemain, String.join(", ", refHeaderCodes)
                );
            }

            return fmResponse;

        } catch (Exception e) {
            log.error("---> PoHeaderService.startRequest() ---> FAILED: {}", e.getMessage(), e);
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
                    getFmHandlerRegistry().deleteData(context, BusinessType.PO.getValue(), id);
                } catch (Exception exFM) {
                    log.error("---> FM rollback FAILED: {}", exFM.getMessage(), exFM);
                }

                // Rollback RefUsage
                try {
                    handleRefUsage(context, entity.getTransType(), entity.getCode(), entity.getId(),
                            BaseRefUsageService.ActionType.CANCEL, false);
                } catch (Exception exRef) {
                    log.error("---> RefUsage rollback FAILED: {}", exRef.getMessage(), exRef);
                }
            }
        }
    }*/

    /**
     * Mở đơn mua hàng đã phê duyệt ra để sửa — TASK-008789.
     *
     * <p>Không đụng tới quy trình: đơn đã duyệt thì process của nó đã đóng. Lúc người dùng bấm gửi
     * duyệt lại, {@code startRequest} mở vòng mới như bình thường.
     *
     * <p><b>Đơn đã sang SAP thì không cho sửa.</b> Số chứng từ (EBELN) đã tồn tại bên SAP mà sửa ở
     * CRM là hai bên lệch nhau, và connector không có đường rút lại chứng từ đã tạo.
     */
    @Transactional(rollbackFor = Exception.class)
    public PoHeader startAdjust(RequestContext context, Long id) {
        PoHeader entity = poHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));
        if (!ApplicationConstants.STATUS_APPROVED.equals(entity.getStatus())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_adjust_only_approved);
        }
        if (entity.getSapPoNumber() != null && !entity.getSapPoNumber().isBlank()) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_adjust_already_synced_sap);
        }
        entity.setStatus(ApplicationConstants.STATUS_ADJUSTING);
        entity.setUpdateBy(context.getRequester());
        return poHeaderRepo.save(entity);
    }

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

        PoHeader entity = poHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));

        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getOrderDate());

        ValidateUtils.validateStatus(entity.getStatus());

        List<PoTransaction> poTransactions = poTransactionRepo
                .findByCompanyIdAndHeaderId(context.getCompanyId(), id)
                .toList();

        if (ObjectUtils.isEmpty(poTransactions)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_transaction);
        }
        DuplicateItemStorageValidator.validatePoEntities(poTransactions, context, entityReferenceResolver);

        Set<String> refHeaderCodes = poTransactions.stream()
                .map(PoTransaction::getRefHeaderCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(entity.getSupplier())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_supplier);
        }

        String entityName = StringUtils.toEntityName(PoHeader.class);

        FMResponse fmResponse;

        boolean refUsageCreated = false;
        boolean fmCreated;

        // 1. Save RefUsage
        try {
            handleRefUsage(
                    context,
                    entity.getTransType(),
                    entity.getCode(),
                    entity.getId(),
                    BaseRefUsageService.ActionType.SAVE,
                    false
            );

            refUsageCreated = true;
        } catch (Exception ex) {
            log.error("---> Save RefUsage FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 2. Create FM
        try {
            fmResponse = getFmHandlerRegistry().createData(
                    context,
                    BusinessType.PO.getValue(),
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

        // 3. Update PO status
        try {
            entity.setStatus(processStatus);
            poHeaderRepo.saveAndFlush(entity);
            poTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
        } catch (Exception ex) {
            rollbackFm(context, id, fmCreated);
            rollbackRefUsage(context, entity, refUsageCreated);

            log.error("---> Update PO Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 4. Update PR status
        try {
            int countUpdateStatus = prHeaderRepo.updateRequestStatusPartialByRefUsage(
                    context.getCompanyId(),
                    entity.getCode()
            );

            log.warn(
                    "---> PoHeaderService.startRequest() ---> Count Update Status PR: {}",
                    countUpdateStatus
            );
        } catch (Exception ex) {
            rollbackFm(context, id, fmCreated);
            rollbackRefUsage(context, entity, refUsageCreated);

            log.error("---> Update PR Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 5. Update Remain
        try {
            if (ObjectUtils.isNotEmpty(refHeaderCodes)) {
                int countUpdateRemain = poTransactionRepo.updateUsedRemainQtyAtTime(
                        context.getCompanyId(),
                        refHeaderCodes
                );

                log.warn(
                        "---> PoHeaderService.startRequest() ---> Update Remain Count: {}, by HeaderCodes: {}",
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

        // 6. Workflow is deliberately the final side effect. All local writes have
        // executed in the current transaction; a workflow error rolls them all back.
        if (startWorkflow) {
            try {
                Map<String, Object> variables = MapUtils.processMapperData(
                        JsonObject.mapFrom(entity).getMap()
                );
                variables.put("root_id", entity.getId());
                variables.put("total_amount_value", MoneyUtils.format(entity.getTotalAmount()));
                variables.put("total_amount_text", MoneyUtils.toVietnameseWords(entity.getTotalAmount()));

                workflowService.startRequest(
                        context,
                        entity.getId(),
                        entityName,
                        ApplicationConstants.WorkflowRootType.PO.name(),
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

        return fmResponse;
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
                    BusinessType.PO.getValue(),
                    id
            );
        } catch (Exception ex) {
            log.error("---> Rollback FM FAILED: {}", ex.getMessage(), ex);
        }
    }

    private void rollbackRefUsage(
            RequestContext context,
            PoHeader entity,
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
            PoHeader entity,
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
                    ApplicationConstants.WorkflowRootType.PO.name()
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
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        try {
            // 2. Neu NEW → update truc tiep khong can qua workflow
            if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
                entity.setStatus(processStatus);
                poHeaderRepo.save(entity);
                return null;
            }

            // 3. Xu ly huy du lieu so luong tham chieu
            handleRefUsage(context, entity.getTransType(), entity.getCode(), entity.getId(), ActionType.CANCEL, false);

            // 4. Workflow cancel
            String entityName = StringUtils.toEntityName(PoHeader.class);
            workflowService.cancelRequest(context, entity.getId(), entityName, ApplicationConstants.WorkflowRootType.PO.name());

            entity.setStatus(processStatus);
            poHeaderRepo.save(entity);

            // 5. Update status PR ---> (Cap nhap trang thai ve moi neu no duoc huy bo)
            int countUpdateStatus = prHeaderRepo.updateRequestStatusOpenByRefUsage(context.getCompanyId(), entity.getCode());
            log.warn("---> PoHeaderService.cancelRequest() ---> Count Update Status Open PR: {}", countUpdateStatus);

            // 6. FM Handler (success)
            return getFmHandlerRegistry().changeStatusData(
                    context,
                    BusinessType.PO.getValue(),
                    rootId,
                    processStatus
            );
        } catch (Exception e) {
            log.error("---> PoHeaderService.cancelRequest() ---> Error: {}", e.getMessage(), e);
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

        // Validate trang thai
        ValidateUtils.validateStatusCancel(processStatus);

        // 1. Lay entity
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        validateNoActiveGrReference(context, entity);

        // 2. Neu NEW → update truc tiep khong can qua workflow
        if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
            try {
                entity.setStatus(processStatus);
                poHeaderRepo.save(entity);
                poTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
                poPrAmountUsageService.removeByPoHeaderId(entity.getId());
                return null;
            } catch (Exception ex) {
                log.error("---> Workflow Cancel FAILED: {}", ex.getMessage(), ex);
                if (!ex.getMessage().contains("process-instance-not-found")) {
                    throw new BusinessException(ex.getMessage());
                }
            }
        }

        String entityName = StringUtils.toEntityName(PoHeader.class);

        // 3. Workflow cancel
        if (cancelWorkflow) {
            try {
                workflowTxService.cancelRequest(
                        context,
                        entity.getId(),
                        entityName,
                        ApplicationConstants.WorkflowRootType.PO.name()
                );
            } catch (Exception ex) {
                log.error("---> Workflow Cancel FAILED: {}", ex.getMessage(), ex);
                throw new BusinessException(ex.getMessage());
            }
        }

        // 4. Update PO status
        try {
            entity.setStatus(processStatus);
            poHeaderRepo.save(entity);
            poTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
        } catch (Exception ex) {
            log.error("---> Update PO Cancel Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 5. Update status PR
        try {
            int countUpdateStatus = prHeaderRepo.updateRequestStatusOpenByRefUsage(
                    context.getCompanyId(),
                    entity.getCode()
            );

            log.warn(
                    "---> PoHeaderService.cancelRequest() ---> Count Update Status Open PR: {}",
                    countUpdateStatus
            );
        } catch (Exception ex) {
            log.error("---> Update PR Open Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 6. Cancel RefUsage
        try {
            handleRefUsage(
                    context,
                    entity.getTransType(),
                    entity.getCode(),
                    entity.getId(),
                    ActionType.CANCEL,
                    false
            );
        } catch (Exception ex) {
            log.error("---> Cancel RefUsage FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 6.1. Xoa theo doi gia tri PO vs PR (khong che PO vs PR) cua PO bi huy
        try {
            poPrAmountUsageService.removeByPoHeaderId(entity.getId());
        } catch (Exception ex) {
            log.error("---> Remove PoPrAmountUsage FAILED: {}", ex.getMessage(), ex);
        }

        // 7. FM Handler change status
        try {
            return getFmHandlerRegistry().changeStatusData(
                    context,
                    BusinessType.PO.getValue(),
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
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));
        validateSupportCancellationStatus(entity.getStatus());
        return cancelRequest(context, ApplicationConstants.STATUS_CANCELLED, request, cancelWorkflow);
    }

    private void validateSupportCancellationStatus(Integer status) {
        if (!Set.of(ApplicationConstants.STATUS_APPROVED, ApplicationConstants.STATUS_PENDING).contains(status)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }
    }

    private void validateSupportToleranceStatus(Integer status) {
        if (!Set.of(
                ApplicationConstants.STATUS_APPROVED,
                ApplicationConstants.STATUS_PENDING,
                ApplicationConstants.STATUS_NEW
        ).contains(status)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }
    }

    private void validateNoActiveGrReference(RequestContext context, PoHeader entity) {
        Set<Long> transactionIds;
        try (Stream<PoTransaction> transactions = poTransactionRepo.findByCompanyIdAndHeaderId(
                context.getCompanyId(), entity.getId()
        )) {
            transactionIds = transactions
                    .map(PoTransaction::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        }

        if (!transactionIds.isEmpty()
                && grTransactionRepo.existsActiveReferenceToPo(
                context.getCompanyId(), transactionIds, entity.getCode()
        )) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        ValidateUtils.validateInput(rootId);

        // 1. Lay entity
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        try {
            // 2. Kiem tra chan ky
            supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getOrderDate());

            // 3. Update status & state
            entity.setStatus(status);

            boolean hasError = false;
            if (CompareUtil.compare(status, ApplicationConstants.STATUS_APPROVED)) {
                // Xu ly luu log
                Instant start = Instant.now();
                String method = "PoHeaderService ---> finishRequest() ---> Type: " + entity.getType();
                LogSyncData logSyncData = LogSyncData.of(context, entity.getCode(), method, entity.getType(), ApplicationConstants.LogSyncDataStatus.INIT.name());

                try {
                    List<PoTransactionDTO> transactionDTOs = getTransactionDTOs(context, rootId);
                    // Xu ly gia
                    processItemPriceBank(context, entity, transactionDTOs);
                    // Dong PR khi het PO
                    processCloseStatus(context, transactionDTOs);
                } catch (Exception e) {
                    hasError = true;
                    logSyncData.setStatus(ApplicationConstants.ENTITY_INACTIVE);
                    logSyncData.setState(ApplicationConstants.LogSyncDataStatus.ERROR.name());
                    logSyncData.setMessageError(e.getMessage());
                    logSyncData.setStackTrace(ExceptionUtils.getStackTrace(e));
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
                    log.error("---> PoHeaderService.finishRequest() ---> Error rollback status: {}", prevStatus);
                    entity.setStatus(prevStatus);
                }
            }

            poHeaderRepo.save(entity);
            poTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), status);

            if (!hasError) {
                // 3. Success → FM Handler
                try {
                    getFmHandlerRegistry().changeStatusData(
                            context,
                            BusinessType.PO.getValue(),
                            rootId,
                            status
                    );

                    // 4. Gui thong bao den nguoi tao
                    notifyForPoWithCreateBy(context, entity);
                } catch (Exception e) {
                    log.error("---> PoHeaderService.finishRequest() ---> FM changeStatusData() ---> Error: {}", e.getMessage());
                }

                /*
                 * 5. CRM→SAP: day don mua hang sang connector khi duyet xong.
                 *
                 * Truoc day loi goi nay CHI nam trong changeStatus() — duong doi trang thai thu cong
                 * (PUT /po-header/change-status). Quy trinh duyet lai di qua finishRequest()
                 * (taskcenter goi POST /po-header/finish-request), nen duyet xong khong he ban gi:
                 * log khong co dong "SAP PO sync", sap_integration_service.sync_log khong co luot day PO nao.
                 *
                 * Dat SAU khoi FM va trong nhanh !hasError co chu dich: finishRequest co duong lui
                 * trang thai khi hasError (dong 1376), ban truoc thi SAP nhan don ma ben minh da lui
                 * ve chua duyet. Loi day SAP tu nuot ben trong SapPoProcess.publish() nen khong lam
                 * hong giao dich duyet.
                 */
                if (CompareUtil.compare(status, ApplicationConstants.STATUS_APPROVED)) {
                    sapPoProcess.syncOnApproval(context, entity);
                }
            }
        } catch (Exception e) {
            log.error("---> PoHeaderService.finishRequest() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(e);
        }
    }

    public void validateFromEbidding(RequestContext context, PoRequest dto) {
        validate(context, dto.getHeader());
    }

    private void validate(RequestContext context, PoHeaderDTO dto) {
        validateRequired(dto);
        validatePriceList(context, dto);
    }

    private void validate(RequestContext context, PoHeaderDTO dto, PoHeader entity) {
        validateRequired(dto);
        validatePriceList(context, dto);

        if (ObjectUtils.isNotEmpty(entity)) {
            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_change_code);
            }
        }
    }

    private void validate(RequestContext context, PoHeaderDTO dto, PoHeaderDTO exists) {
        validateRequired(dto);
        validatePriceList(context, dto);

        if (ObjectUtils.isNotEmpty(exists)) {
            if (!Objects.equals(dto.getCode(), exists.getCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_change_code);
            }
        }
    }

    private void validateRequired(PoHeaderDTO dto) {
        if (ObjectUtils.isEmpty(dto.getType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_type);
        }
        /*if (ObjectUtils.isEmpty(dto.getTransType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_trans_type);
        }*/
        if (ObjectUtils.isEmpty(dto.getCurrency())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(dto.getExchangeRate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_exchange_rate);
        }
        /*if (ObjectUtils.isEmpty(dto.getPaymentTerm())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_payment_term);
        }*/
        if (ObjectUtils.isEmpty(dto.getOrderRequestDate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_order_request_date);
        }
        if (ObjectUtils.isEmpty(dto.getOrderDate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_order_date);
        }
        if (ObjectUtils.isEmpty(dto.getDeliveryDate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_delivery_date);
        }
        /*if (ObjectUtils.isEmpty(dto.getSupplier())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_supplier);
        }*/
        if (ObjectUtils.isEmpty(dto.getPurOrgId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_pur_org);
        }
        if (ObjectUtils.isEmpty(dto.getPurGroupId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_blank_pur_group);
        }
    }

    private void validatePriceList(RequestContext context, PoHeaderDTO dto) {
        String priceListCode = dto.getPriceListCode();
        if (ObjectUtils.isNotEmpty(priceListCode)) {
            boolean exists = priceListHeaderRepo.existsByCompanyIdAndCode(
                    context.getCompanyId(),
                    priceListCode
            );

            if (!exists) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.price_list_header_not_found,
                        priceListCode
                );
            }
        }
    }

    public String generateCode(RequestContext context, PoHeaderDTO dto) {
        return supportService.generateCode(context, ApplicationConstants.EntityType.po_header);
    }

    private void processItemPriceBank(RequestContext context, PoHeader header, List<PoTransactionDTO> transactionDTOs) {
        Map<String, Map<String, ItemPriceBankDTO>> req = new HashMap<>();
        Map<String, ItemPriceBankDTO> itemPriceBankMap = new HashMap<>();

        if (ObjectUtils.isEmpty(transactionDTOs)) {
            return;
        }
        for (PoTransactionDTO transaction : transactionDTOs) {
            if (transaction.getItemCode() != null && transaction.getUnitCost() != null) {
                ItemPriceBankDTO itemPriceBankDTO = new ItemPriceBankDTO();
                itemPriceBankDTO.setItemId(transaction.getItemId());
                itemPriceBankDTO.setItemCode(transaction.getItemCode());
                itemPriceBankDTO.setUnitCost(transaction.getUnitCost());
                itemPriceBankDTO.setUnit(transaction.getUnit());

                itemPriceBankMap.put(transaction.getItemCode(), itemPriceBankDTO);
            }
        }
        req.put(header.getSupplier(), itemPriceBankMap);
        itemPriceBankService.create(context, header.getId(), req);
    }

    private void processCloseStatus(RequestContext context, List<PoTransactionDTO> transactionDTOs) {
        // Lay PoTransaction refHeaderCodes
        Set<String> refHeaderCodes = transactionDTOs.stream()
                .map(PoTransactionDTO::getRefHeaderCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(refHeaderCodes)) {
            return;
        }

        // Xu ly lay thong tin phieu da su dung het
        Set<String> closeHeaderCodes = getCloseHeaderCodesByRefUsage(context, refHeaderCodes);

        // Cap nhap du lieu
        if (ObjectUtils.isNotEmpty(closeHeaderCodes)) {
            int updateRecord = prHeaderRepo.updateRequestStatusClose(context.getCompanyId(), closeHeaderCodes, Instant.now());
            log.info("---> PoHeaderService.processCloseStatus() ---> Updated {} PrHeader records to requestStatus=close", updateRecord);

            closeHeaderCodes.forEach(headerCode -> {
                log.info("---> Close Data With FM ---> PR ---> Header Code: {}", headerCode);
                getFmHandlerRegistry().closeData(context, BusinessType.PR.getValue(), headerCode);
            });
        }
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getTransactionDTOs(RequestContext context, Long headerId) {
        try (Stream<PoTransactionDTO> stream = poTransactionRepo
                .getPoTransactionDTOsBy(context.getCompanyId(), headerId, Set.of(-1L))) {
            List<PoTransactionDTO> result = stream.toList();
            entityReferenceResolver.resolvePoTransactions(context, result);
            return result;
        }
    }

    // Da chuyen tu quantity (ref_usage PR-PO, chi ghi khi PO trinh duyet) sang amount
    // (po_pr_amount_usage, ghi ngay khi PO luu ke ca nhap). De giu dung y nghia "chi dong PR khi cac
    // PO DA DUYET da tieu thu het gia tri" (khong tinh PO nhap), query moi
    // PoPrAmountUsageRepo.getApprovedAmountSummaryByPrHeaderCodes LOC THEM po_header.status = 1 -
    // buoc nay thay the cho dac tinh "ref_usage chi ghi khi trinh duyet" truoc day.
    public Set<String> getCloseHeaderCodesByRefUsage(
            RequestContext context,
            Set<String> refHeaderCodes
    ) {
        if (ObjectUtils.isEmpty(refHeaderCodes)) {
            return Collections.emptySet();
        }

        List<PoPrAmountUsageRepo.PoPrAmountUsageCloseSummary> usages =
                poPrAmountUsageService.getApprovedAmountSummaryByPrHeaderCodes(
                        context.getCompanyId(),
                        refHeaderCodes
                );

        if (ObjectUtils.isEmpty(usages)) {
            return Collections.emptySet();
        }

        Map<String, BigDecimal> remainMap = usages.stream()
                .collect(Collectors.toMap(
                        PoPrAmountUsageRepo.PoPrAmountUsageCloseSummary::getPrHeaderCode,
                        dto -> Optional.ofNullable(dto.getRemainAmount()).orElse(BigDecimal.ZERO),
                        BigDecimal::add
                ));

        Set<Long> sourceTransIds = usages.stream()
                .map(PoPrAmountUsageRepo.PoPrAmountUsageCloseSummary::getPrDetailId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(sourceTransIds)) {
            return Collections.emptySet();
        }

        Set<String> headerCodesHasNotUsedTrans =
                prTransactionRepo.findPrHeaderCodesHasTransactionNotUsed(
                        context.getCompanyId(),
                        refHeaderCodes,
                        sourceTransIds
                );

        // remainAmount la BigDecimal(38,6) tinh tu quantity*unitCost nhieu dong cong don - dung <= 0
        // thay vi == 0 nhu quantity cu de tranh truong hop lech sai so lam tron rat nho khong dong
        // duoc PR du ve ban chat da het gia tri.
        return remainMap.entrySet().stream()
                .filter(entry -> MapUtils.safe(entry.getValue()).compareTo(BigDecimal.ZERO) <= 0)
                .map(Map.Entry::getKey)
                .filter(code -> !headerCodesHasNotUsedTrans.contains(code))
                .collect(Collectors.toSet());
    }

    @Override
    protected String getSourceType() {
        return BusinessType.PR.getValue();
    }

    @Override
    protected String getTargetType() {
        return BusinessType.PO.getValue();
    }

    @Override
    protected List<PoTransactionDTO> loadTargetTransactions(RequestContext context, Long targetId) {
        return poTransactionRepo
                .getPoTransactionDTOsBy(context.getCompanyId(), targetId, Set.of(-1L))
                .toList();
    }

    @Override
    protected List<PrTransactionDTO> loadSourceTransactions(RequestContext context, Set<Long> refIds) {
        return prTransactionRepo
                .getByIds(context.getCompanyId(), refIds)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PoHeaderDTO> getByCodes(RequestContext context, Set<String> codes) {
        try (Stream<PoHeaderDTO> stream = poHeaderRepo.getByCodes(context.getCompanyId(), new HashSet<>(codes))) {
            List<PoHeaderDTO> result = stream.toList();
            refUsagePoService.enrichPoHeaders(context, result);
            return result;
        }
    }

    @Transactional(readOnly = true)
    public List<PoOpenSupplyDTO> getOpenSupplyByItemCodes(RequestContext context, Set<String> itemCodes) {
        if (ObjectUtils.isEmpty(itemCodes)) {
            return List.of();
        }
        Set<Long> itemIds = entityReferenceResolver.resolveItemIdsByCodes(context, itemCodes);
        if (itemIds.isEmpty()) {
            return List.of();
        }
        List<PoOpenSupplyDTO> list = poTransactionRepo.findOpenSupplyByItemIds(context.getCompanyId(), itemIds).toList();
        entityReferenceResolver.resolvePoOpenSupplies(context, list);
        return list;
    }

    private ImportHandlerFactory<PoHeaderDTO> getImportHandlerFactory() {
        return StaticContextAccessor.getBean(ImportHandlerFactory.class);
    }

    @Transactional
    public ImportResult importData(RequestContext context, ImportRequest<PoHeaderDTO> request) {
        return getImportHandlerFactory().importData(context, request);
    }

    @Transactional(readOnly = true)
    public void testNotify(RequestContext context, Long id) {
        PoHeader entity = poHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));
        // Send
        notifyForPoWithCreateBy(context, entity);
    }

    @Transactional(readOnly = true)
    public void notifyForPoWithCreateBy(RequestContext context, PoHeader entity) {
        Map<String, Object> data = BeanMapUtils.toSnakeCaseMap(entity);
        data.put("root_id", entity.getId());
        data.put("total_amount_value", MoneyUtils.format(entity.getTotalAmount()));
        data.put("total_amount_text", MoneyUtils.toVietnameseWords(entity.getTotalAmount()));
        data.put("created_by", entity.getCreateBy());

        // 1. Lấy lịch sử workflow của PO
        String entityName = StringUtils.toEntityName(PoHeader.class); // Đã sửa: PoHeader.class
        List<Map<String, Object>> workflowApiHistoryByApps = workflowApi.getHistoryByApp(
                context, entity.getId(), entityName, ApplicationConstants.WorkflowRootType.PO.name()
        );
        Map<String, Object> workflow = ObjectUtils.isNotEmpty(workflowApiHistoryByApps) ? workflowApiHistoryByApps.getLast() : null;
        String lastApproved = MapUtils.getLatestApproved(workflow);
        data.put("last_approved", lastApproved);

        // 2. Gom các User ID cần query thông tin (lọc null & lấy trùng lặp)
        List<String> userIdsToFetch = Stream.of(lastApproved, entity.getCreateBy())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<String, Map<String, Object>> userInfoMap = null;
        if (ObjectUtils.isNotEmpty(userIdsToFetch)) {
            try {
                // Chuyển List sang mảng String[] để truyền vào varargs String... users
                userInfoMap = userService.getUserInfo(
                        context.getCompanyId(),
                        userIdsToFetch.toArray(new String[0])
                );
            } catch (Exception e) {
                // Log lỗi nếu cần thiết
            }
        }

        // 3. Lấy tên/username tương ứng của từng người
        String lastedUserApprovedName = Optional.ofNullable(userInfoMap)
                .map(map -> map.get(lastApproved))
                .map(userMap -> (String) userMap.get("fullName"))
                .orElse(null);

        String createdByName = Optional.ofNullable(userInfoMap)
                .map(map -> map.get(entity.getCreateBy()))
                .map(userMap -> (String) userMap.get("fullName"))
                .orElse(null);

        // Đưa tên vào map data
        data.put("lasted_user_approved", lastedUserApprovedName);
        data.put("created_by_name", createdByName);

        // 4. Gom danh sách nhận thông báo (involves)
        Set<String> involves = Stream.of(entity.getCreateBy())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // 5. Build dữ liệu thông báo cho PO
        NoticeRequest request = NoticeRequest.build(
                ApplicationConstants.Entity.po_header.getValue(), "WF_TASK", "close", data, involves
        );

        // 6. Gửi thông báo
        getNoticeFactory().send(
                context,
                request,
                Set.of(ApplicationConstants.KeyMapper.web.getKey(), ApplicationConstants.KeyMapper.email.getKey())
        );
    }

    private Set<String> resolveMatchedPoCodes(Long companyId, PoHeaderSearch search) {
        Set<String> grCodes = ObjectUtils.isNotEmpty(search.getGrCodes()) ? search.getGrCodes() : search.getGrHeaderCodes();
        Set<String> invCodes = search.getInvCodes();
        Set<String> invoiceDocNos = search.getInvoiceDocNos();

        boolean hasGrCodes = ObjectUtils.isNotEmpty(grCodes) && !grCodes.contains("#");
        boolean hasInvCodes = ObjectUtils.isNotEmpty(invCodes) && !invCodes.contains("#");
        boolean hasInvoiceDocNos = ObjectUtils.isNotEmpty(invoiceDocNos) && !invoiceDocNos.contains("#");

        if (!hasGrCodes && !hasInvCodes && !hasInvoiceDocNos) {
            return null;
        }

        Set<String> result = null;

        // 1. Lọc theo mã GR
        if (hasGrCodes) {
            Set<String> matchedPo = refUsageRepo.findPoCodesByGrCodes(companyId, grCodes);
            result = new HashSet<>(matchedPo);
        }

        // 2. Lọc theo mã Phiếu nhập kho (INV-GR)
        if (hasInvCodes) {
            Set<String> grFromInv = refUsageRepo.findGrCodesByTargetCodes(companyId, "INV-GR", invCodes);
            Set<String> poFromInv = new HashSet<>();
            if (ObjectUtils.isNotEmpty(grFromInv)) {
                poFromInv.addAll(refUsageRepo.findPoCodesByGrCodes(companyId, grFromInv));
            }
            if (result == null) {
                result = new HashSet<>(poFromInv);
            } else {
                result.retainAll(poFromInv);
            }
        }

        // 3. Lọc theo Số phiếu hóa đơn (INVOICE_AP)
        if (hasInvoiceDocNos) {
            // Hóa đơn trực tiếp từ PO
            Set<String> directPo = refUsageRepo.findPoCodesByInvoiceDocNos(companyId, invoiceDocNos);
            Set<String> poFromInvoice = new HashSet<>(directPo);

            // Hóa đơn kéo từ GR
            Set<String> grFromInvoice = refUsageRepo.findGrCodesByTargetCodes(companyId, "INVOICE_AP", invoiceDocNos);
            if (ObjectUtils.isNotEmpty(grFromInvoice)) {
                poFromInvoice.addAll(refUsageRepo.findPoCodesByGrCodes(companyId, grFromInvoice));
            }

            if (result == null) {
                result = new HashSet<>(poFromInvoice);
            } else {
                result.retainAll(poFromInvoice);
            }
        }

        return result != null ? result : Collections.emptySet();
    }

    private void enrichPoRefCodes(Long companyId, List<PoHeaderDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }
        Set<String> poCodes = list.stream()
                .map(PoHeaderDTO::getCode)
                .filter(code -> code != null && !code.isBlank())
                .collect(Collectors.toSet());
        if (poCodes.isEmpty()) {
            return;
        }

        // Bước 1: Query liên kết trực tiếp cấp 1 từ PO
        List<Object[]> directRefs = refUsageRepo.findDirectRefsByPoCodes(companyId, poCodes);

        Map<String, Set<String>> grMap = new HashMap<>();
        Map<String, Set<String>> invMap = new HashMap<>();
        Map<String, Set<String>> invoiceMap = new HashMap<>();
        Map<String, Set<String>> grToPoMap = new HashMap<>();

        for (Object[] row : directRefs) {
            String poCode = (String) row[0];
            String targetType = (String) row[1];
            String targetCode = (String) row[2];
            if (targetCode == null || targetCode.isBlank()) {
                continue;
            }
            if ("GR".equals(targetType)) {
                grMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(targetCode);
                grToPoMap.computeIfAbsent(targetCode, k -> new LinkedHashSet<>()).add(poCode);
            } else if ("INVOICE_AP".equals(targetType)) {
                invoiceMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(targetCode);
            } else if ("INV-GR".equals(targetType)) {
                invMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(targetCode);
            }
        }

        // Bước 2: Query liên kết cấp 2 từ GR (nếu có GR)
        Set<String> allGrCodes = grToPoMap.keySet();
        if (!allGrCodes.isEmpty()) {
            List<Object[]> grRefs = refUsageRepo.findRefCodesByGrCodes(companyId, allGrCodes);
            for (Object[] row : grRefs) {
                String grCode = (String) row[0];
                String targetType = (String) row[1];
                String targetCode = (String) row[2];
                if (targetCode == null || targetCode.isBlank()) {
                    continue;
                }
                Set<String> relatedPoCodes = grToPoMap.get(grCode);
                if (relatedPoCodes != null) {
                    for (String poCode : relatedPoCodes) {
                        if ("INV-GR".equals(targetType)) {
                            invMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(targetCode);
                        } else if ("INVOICE_AP".equals(targetType)) {
                            invoiceMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(targetCode);
                        }
                    }
                }
            }
        }

        // Bước 3: Query liên kết cấp 3 từ INV sang Hóa đơn (PO-IV.3) qua scm-inv-service
        Set<String> allInvCodes = invMap.values().stream()
                .flatMap(Set::stream)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toSet());
        if (!allInvCodes.isEmpty()) {
            Map<String, List<String>> invToInvoices = invRefClient.findInvoicesByInvCodes(companyId, allInvCodes);
            if (invToInvoices != null && !invToInvoices.isEmpty()) {
                for (Map.Entry<String, Set<String>> entry : invMap.entrySet()) {
                    String poCode = entry.getKey();
                    for (String invCode : entry.getValue()) {
                        List<String> invDocNos = invToInvoices.get(invCode);
                        if (invDocNos != null) {
                            for (String docNo : invDocNos) {
                                if (StringUtils.isNotBlank(docNo)) {
                                    invoiceMap.computeIfAbsent(poCode, k -> new LinkedHashSet<>()).add(docNo);
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bước 4: Gán vào từng DTO (null nếu rỗng để UI render ô trống)
        for (PoHeaderDTO dto : list) {
            if (dto.getCode() == null) continue;
            Set<String> grs = grMap.get(dto.getCode());
            dto.setGrCodes(grs != null && !grs.isEmpty() ? new ArrayList<>(grs) : null);

            Set<String> invs = invMap.get(dto.getCode());
            dto.setInvCodes(invs != null && !invs.isEmpty() ? new ArrayList<>(invs) : null);

            Set<String> invoices = invoiceMap.get(dto.getCode());
            dto.setInvoiceDocNos(invoices != null && !invoices.isEmpty() ? new ArrayList<>(invoices) : null);
        }
    }

}
