package com.xdp.po.service;


import com.xdp.po.dto.response.StockLimitInfoResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.RemainingInfoDTO;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.dto.search.GrTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.service.base.BaseTransactionService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.SiteRequest;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;
import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

import com.xdp.po.service.support.EntityReferenceResolver;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrTransactionService extends BaseTransactionService<GrTransactionDTO> {

    final GrHeaderRepo grHeaderRepo;
    final GrTransactionRepo grTransactionRepo;
    final GrTransactionCustomRepo grTransactionCustomRepo;

    final SupportService supportService;
    final GrHeaderService grHeaderService;
    final PoHeaderService poHeaderService;

    final TransactionProcessor transactionProcessor;

    final MdPoCatalog mdCatalog;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;
    final EntityReferenceResolver entityReferenceResolver;
    final RefUsagePoService refUsagePoService;
    final GrReceiptExpiryService grReceiptExpiryService;
    final GrInvSyncConfigService grInvSyncConfigService;

    @Transactional(readOnly = true)
    public Page<GrTransactionDTO> search(RequestContext context, GrTransactionSearch search, Pageable pageable) {
        entityReferenceResolver.resolveSearchReferences(context, search);

        Page<GrTransactionDTO> page = grTransactionRepo.search(
                context.getCompanyId(),
                search.getGrHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                // search.isRemainingStock(),
                search.getStatus(),
                pageable
        );

        List<GrTransactionDTO> list = page.stream().toList();

        if (ObjectUtils.isEmpty(list)) {
            return new PageImpl<>(list, pageable, 0);
        }

        processBindData(context, list, false);

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    public InfoResponse processSaveV2(
            RequestContext context, Long headerId,
            TransactionRequest<GrTransactionDTO> request
    ) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, headerDTO.getTransDate());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(headerDTO.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
        }

        // Xu ly luu du lieu
        Map<Long, List<InfoMessageDTO>> infoMessages = transactionProcessor.process(context, BusinessType.GR.getValue(), headerDTO, request);

        InfoResponse response = new StockLimitInfoResponse(headerDTO.getStockLimit());
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    @Transactional
    public GrTransactionDTO create(RequestContext context, Long grHeaderId, GrTransactionDTO dto) {
        validate(context, null, dto);
        GrHeader grHeader = grHeaderService.findById(context, grHeaderId);
        validateExpiry(context, grHeader, dto, null);
        dto.setCode(generateCode(context, grHeader));
        GrTransaction entity = GrTransaction.create(context, grHeader, dto);
        grTransactionRepo.save(entity);
        GrTransactionDTO result = getById(context, entity.getId());
        result.setStockLimit(dto.getStockLimit());
        return result;
    }

    @Transactional
    public GrTransactionDTO update(RequestContext context, Long id, GrTransactionDTO dto) {
        GrTransaction entity = findEntityById(context, id);
        validate(context, entity, dto);
        validateExpiry(context, grHeaderService.findById(context, entity.getHeaderId()), dto,
                MapperUtils.copy(entity, new GrTransactionDTO()));
        entity.update(context, dto);
        grTransactionRepo.save(entity);
        GrTransactionDTO result = getById(context, id);
        result.setStockLimit(dto.getStockLimit());
        return result;
    }

    private void validateExpiry(RequestContext context, GrHeader header, GrTransactionDTO dto, GrTransactionDTO stored) {
        if (!Objects.equals(header.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }
        // Resolve tham chiếu và lấy syncAuto server trước khi kiểm tra ngày với bản DB.
        RefTransactionResponse<GrTransactionDTO> refs = new RefTransactionResponse<>();
        entityReferenceResolver.resolveGrTransactionsForSave(context, List.of(dto), refs);
        GrHeaderDTO headerDTO = MapperUtils.copy(header, new GrHeaderDTO());
        headerDTO.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());
        grReceiptExpiryService.validateLine(context, headerDTO, dto, stored,
                refs.getItemDTOMap().get(dto.getItemCode()));
        header.setStockLimit(headerDTO.getStockLimit());
        dto.setStockLimit(headerDTO.getStockLimit());
        header.setSyncAuto(headerDTO.getSyncAuto());
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        GrTransaction entity = findEntityById(context, id);
        GrHeader grHeader = grHeaderService.findById(context, entity.getHeaderId());

        // Chi xoa duoc khi GR Header o trang thai MOI
        if (!Objects.equals(grHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        grTransactionRepo.delete(entity);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cloneTransactions(RequestContext context, GrHeader header) {
        if (ObjectUtils.isEmpty(header)) {
            return;
        }
        if (!Objects.equals(header.getTransType(), BusinessType.GI_RET.getValue())) {
            return;
        }

        String refCode = header.getRefCode();
        if (ObjectUtils.isEmpty(refCode)) {
            throw new BusinessException(ValidationCode.gr_header_not_blank_ref_code);
        }

        GrHeaderDTO refGrHeader = grHeaderRepo.getByCode(context.getCompanyId(), refCode)
                .orElseThrow(() -> new EntityNotFoundException(GrHeaderDTO.class, refCode));

        // Trang thai dong khong duoc Clone
        if (Objects.equals(refGrHeader.getRequestStatus(), ApplicationConstants.BusinessStatus.CLOSE.getValue())) {
            throw new BusinessException(ValidationCode.gr_header_exists_close);
        }

        boolean checkExists = grTransactionRepo.checkExitsByRefCode(context.getCompanyId(), refCode) > 0;
        if (checkExists) {
            throw new BusinessException(ValidationCode.gr_header_exists_trans_code);
        }

        AtomicReference<BigDecimal> totalAmount = new AtomicReference<>(BigDecimal.ZERO);
        List<GrTransactionDTO> cloneTransactions = new ArrayList<>();

        grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), refCode)
                .forEach(transaction -> {
                    String code = header.getCode() + ApplicationConstants.TransactionCode._GRT_.name() + transaction.getId();

                    transaction.setRefId(transaction.getId());
                    transaction.setRefCode(transaction.getCode());
                    transaction.setRefHeaderCode(refCode);
                    transaction.setHeaderId(header.getId());
                    transaction.setHeaderCode(header.getCode());
                    transaction.setId(SnowflakeId.getInstance().nextId());
                    transaction.setCode(code);
                    transaction.setNew(true);

                    transaction.updateAudit(context);

                    BigDecimal amount = transaction.updateAmount(transaction);
                    totalAmount.updateAndGet(t -> t.add(amount));

                    cloneTransactions.add(transaction);
                });

        if (ObjectUtils.isEmpty(cloneTransactions)) {
            throw new BusinessException(ValidationCode.gr_header_not_found_transaction);
        }

        // Gan tien cho Header
        header.setTotalAmount(totalAmount.get());

        // Luu du lieu
        grTransactionCustomRepo.processSaveAll(context, cloneTransactions);
    }

    @Transactional(readOnly = true)
    private GrTransaction findEntityById(RequestContext context, Long id) {
        return grTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public GrTransactionDTO getById(RequestContext context, Long id) {
        List<GrTransactionDTO> result;
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getByIds(context.getCompanyId(), Set.of(id))) {
            result = stream.toList();
        }
        if (result.isEmpty()) throw new EntityNotFoundException(GrTransaction.class, id);
        entityReferenceResolver.resolveGrTransactions(context, result);
        return result.getFirst();
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getByIds(context.getCompanyId(), ids)) {
            List<GrTransactionDTO> result = stream.toList();
            entityReferenceResolver.resolveGrTransactions(context, result);
            return result;
        }
    }

    @Transactional(readOnly = true)
    public GrTransactionDTO getByCode(RequestContext context, String code) {
        return grTransactionRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(GrTransaction.class, code));
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByCodes(RequestContext context, Set<String> codes) {
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getByCodes(context.getCompanyId(), codes)) {
            List<GrTransactionDTO> result = stream.toList();
            entityReferenceResolver.resolveGrTransactions(context, result);
            return result;
        }
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> inventoryLines(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) return List.of();
        if (codes.size() > 200 || codes.contains("#")) throw new BusinessException(ValidationCode.request_invalid);
        List<GrTransactionDTO> result = grTransactionRepo.inventoryLines(context.getCompanyId(), codes, STATUS_APPROVED)
                .stream().map(t -> com.xdp.lib.utils.MapperUtils.copy(t, new GrTransactionDTO())).toList();
        entityReferenceResolver.resolveGrTransactions(context, result);
        return result;
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeader(RequestContext context, Long headerId) {
        try (Stream<GrTransactionProjection> stream = grTransactionRepo.findByHeaderId(context.getCompanyId(), headerId)) {
            List<GrTransactionDTO> result = stream.map(GrTransactionDTO::toDTO).toList();
            entityReferenceResolver.resolveGrTransactions(context, result);
            return result;
        }
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeaderId(RequestContext context, Long headerId) {
        GrHeaderDTO headerDTO = grHeaderService.getById(context, headerId);
        List<GrTransactionDTO> list;

        if (Objects.equals(headerDTO.getTransType(), BusinessType.GI_RET.getValue())) {
            list = grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), headerId, Set.of(-1L), Set.of(-1L), -1).toList();
        } else {
            list = getByHeader(context, headerId);
        }

        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list, false);

        return list;
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeaderCode(RequestContext context, String poHeaderCode) {
        List<GrTransactionDTO> list;
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), poHeaderCode, -1)) {
            list = stream.toList();
        }
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list, false);

        return list;
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getAvailableForGiReturn(RequestContext context, String grHeaderCode) {
        GrHeaderDTO header = grHeaderRepo.getByCode(context.getCompanyId(), grHeaderCode)
                .orElseThrow(() -> new EntityNotFoundException(GrHeaderDTO.class, grHeaderCode));
        if (!Objects.equals(header.getStatus(), STATUS_APPROVED)
                || Objects.equals(header.getTransType(), BusinessType.GI_RET.getValue())) {
            throw new BusinessException(ValidationCode.gr_header_gi_return_invalid_source_status);
        }

        List<GrTransactionDTO> sources;
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getGrTransactionDTOsBy(
                context.getCompanyId(), grHeaderCode)) {
            sources = stream.toList();
        }
        Set<Long> ids = sources.stream().map(GrTransactionDTO::getId).collect(Collectors.toSet());
        Map<Long, BigDecimal> used = ObjectUtils.isEmpty(ids) ? Collections.emptyMap()
                : grTransactionRepo.findOtherActiveReturns(context.getCompanyId(), ids, -1L).stream()
                .collect(Collectors.groupingBy(GrTransaction::getRefId,
                        Collectors.reducing(BigDecimal.ZERO, GrTransaction::getQuantity, BigDecimal::add)));

        List<GrTransactionDTO> result = sources.stream().peek(source -> {
            BigDecimal returned = used.getOrDefault(source.getId(), BigDecimal.ZERO);
            source.setRemainingInfo(RemainingInfoDTO.builder()
                    .totalQuantity(source.getQuantity())
                    .usedQuantity(returned)
                    .remainingQuantity(source.getQuantity().subtract(returned))
                    .otherRemainQuantity(source.getQuantity().subtract(returned))
                    .build());
        }).filter(source -> source.getRemainingInfo().getRemainingQuantity().signum() > 0).toList();
        processBindData(context, result, false, false);
        return result;
    }

    /*public void processTotalAmount(List<GrTransaction> transactions, GrHeader header) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (GrTransaction transaction : transactions) {
            if (ObjectUtils.isNotEmpty(transaction.getTotalAmount())) {
                totalAmount = totalAmount.add(transaction.getTotalAmount());
            }
        }
        header.setTotalAmount(totalAmount);

        grHeaderRepo.save(header);
    }*/

    private void processBindData(RequestContext context, List<GrTransactionDTO> list, boolean hasRef) {
        processBindData(context, list, hasRef, true);
    }

    private void processBindData(RequestContext context, List<GrTransactionDTO> list, boolean hasRef,
                                 boolean withInventoryProgress) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        entityReferenceResolver.resolveGrTransactions(context, list);

        Set<String> itemCodes = new HashSet<>();
        Set<Long> headerIds = new HashSet<>();
        List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();
        list.forEach(dto -> {
            if (withInventoryProgress && !hasRef && dto.getHeaderId() != null) {
                headerIds.add(dto.getHeaderId());
            }
            if (hasRef) {
                // Bind du lieu cho FE do phai tu gan lai
                dto.setRefHeaderCode(dto.getHeaderCode());
                dto.setRefCode(dto.getCode());
                dto.setRefId(dto.getId());
            }
            if (ObjectUtils.isNotEmpty(dto.getItemCode())) {
                itemCodes.add(dto.getItemCode());
            }

            InfoExchangeDTO infoExchangeDTO = InfoExchangeDTO.builder()
                    .siteCode(dto.getSiteCode())
                    .warehouseCode(dto.getWarehouseCode())
                    .itemCode(dto.getItemCode())
                    .build();
            exchangeDTOs.add(infoExchangeDTO);
        });

        Map<String, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemCodes)
                ? mdCatalog.itemsWithExchangesByCodes(context, itemCodes)
                : new HashMap<>();

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context, exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteCode(), item.getWarehouseCode(), item.getItemCode())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOByMap.getOrDefault(dto.getItemCode(), new ItemDTO());
            dto.setItemCode(itemDTO.getCode());
            dto.setItemName(itemDTO.getName());
            dto.setItemAccountId(itemDTO.getAccountId());
            dto.setItemType(itemDTO.getItemType());
            dto.setGoodsGroupCode(itemDTO.getGoodsGroupCode());
            if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                dto.setUnitBase(itemDTO.getUnit());
            }

            String key = StringUtils.buildMultiKey(dto.getSiteCode(), dto.getWarehouseCode(), dto.getItemCode());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);
        });
        refUsagePoService.enrichGrTransactions(context, list, itemDTOByMap);
        if (!hasRef && !headerIds.isEmpty()) {
            Set<String> approvedCodes;
            // Đọc header đúng tenant một batch; không dùng trạng thái line thay cho trạng thái GR.
            try (Stream<GrHeader> headers = grHeaderRepo.findByCompanyIdAndIdIn(context.getCompanyId(), headerIds)) {
                approvedCodes = headers.filter(header -> STATUS_APPROVED.equals(header.getStatus())
                                && BusinessType.GR_PO.getValue().equals(header.getTransType()))
                        .map(GrHeader::getCode).collect(Collectors.toSet());
            }
            refUsagePoService.enrichApprovedInventoryQuantities(context, list, itemDTOByMap, approvedCodes);
        }
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id, GrTransactionDTO dto
    ) {
        if (ObjectUtils.isEmpty(dto.getItemCode())) {
            handleInfoMessages(
                    showError, infoMessages, id, "item",
                    ValidationCode.gr_transaction_not_blank_item
            );
        }
        if (ObjectUtils.isEmpty(dto.getSiteCode())) {
            handleInfoMessages(
                    showError, infoMessages, id, "site",
                    ValidationCode.gr_transaction_not_blank_site
            );
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseCode())) {
            handleInfoMessages(
                    showError, infoMessages, id, "warehouse",
                    ValidationCode.gr_transaction_not_blank_warehouse
            );
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, id, "unit",
                    ValidationCode.gr_transaction_not_blank_unit
            );
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            handleInfoMessages(
                    showError, infoMessages, id, "quantity",
                    ValidationCode.gr_transaction_not_blank_quantity
            );
        }
    }

    private void validate(RequestContext context, GrTransaction entity, GrTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getRefHeaderCode())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_po_header_id);
        } else {
            PoHeaderDTO headerDTO = poHeaderService.getByCode(context, dto.getRefHeaderCode());
            dto.setRefHeaderCode(headerDTO.getCode());
        }

        if (ObjectUtils.isNotEmpty(entity)) {
            dto.setId(entity.getId());

            if (ObjectUtils.isEmpty(dto.getHeaderId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_blank_gr_header_id);
            } else {
                GrHeader header = grHeaderService.findById(context, dto.getHeaderId());
                dto.setHeaderCode(header.getCode());
            }

            if (!Objects.equals(entity.getHeaderId(), dto.getHeaderId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_gr_header_id);
            }
            if (!Objects.equals(entity.getRefHeaderCode(), dto.getRefHeaderCode())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_po_header_id);
            }
            if (!Objects.equals(entity.getRefId(), dto.getRefId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_po_transaction_id);
            }
        }

        validateBase(dto);
    }

    private void validate(GrTransactionDTO dto) {
        validateBase(dto);
    }

    private void validateBase(GrTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemCode())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_item);
        }
        if (ObjectUtils.isEmpty(dto.getSiteCode())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_site);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseCode())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_warehouse);
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_unit);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_quantity);
        }
    }

    public String generateCode(RequestContext context, GrHeader header) {
        return supportService.generateCode(
                context,
                EntityType.gr_transaction,
                Map.of(GenCodeType.GR_HEADER.getValue(), header.getCode())
        );
    }

    @Override
    protected List<GrTransactionDTO> listByHeaderIds(RequestContext context, String siteCode, Set<Long> headerIds) {
        Long siteId = entityReferenceResolver.resolveSiteId(context, siteCode);
        return grTransactionRepo.getListDataByHeaderIds(context.getCompanyId(), siteId, headerIds).toList();
    }

    @Override
    protected List<GrTransactionDTO> listByTransactionIds(RequestContext context, String siteCode, Set<Long> transactionIds) {
        Long siteId = entityReferenceResolver.resolveSiteId(context, siteCode);
        return grTransactionRepo.getListDataByTransactionIds(context.getCompanyId(), siteId, transactionIds).toList();
    }

    @Override
    protected Long getId(GrTransactionDTO dto) {
        return dto.getId();
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getListByForInv(RequestContext context, SiteRequest siteRequest) {
        List<GrTransactionDTO> list = super.getListByBase(context, siteRequest);
        processBindData(context, list, true);
        return list;
    }


    public List<GrTransactionDTO> getByPoTransactionIds(RequestContext context, Set<Long> poTransactionIds) {
        if (org.springframework.util.CollectionUtils.isEmpty(poTransactionIds)) return List.of();
        return grTransactionRepo.findApprovedByPoTransactionIds(context.getCompanyId(), poTransactionIds)
                .stream().map(t -> com.xdp.lib.utils.MapperUtils.copy(t, new GrTransactionDTO())).toList();
    }

}
