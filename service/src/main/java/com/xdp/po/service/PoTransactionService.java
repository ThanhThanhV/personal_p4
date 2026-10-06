package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.dto.projection.PoTransactionRefProjection;
import com.xdp.po.dto.search.PoTransactionSearch;
import com.xdp.po.factory.PoTransactionExtensionFactory;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.base.BaseTransactionService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.STATUS_NEW;
import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PoTransactionService extends BaseTransactionService<PoTransactionDTO> {

    final PoTransactionRepo poTransactionRepo;

    final SupportService supportService;
    // final PrHeaderService prHeaderService;
    final PoHeaderService poHeaderService;

    final TransactionProcessor transactionProcessor;

    final SharedItemAPI sharedItemAPI;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;
    final EntityReferenceResolver entityReferenceResolver;
    final RefUsagePoService refUsagePoService;
    final PoTransactionExtensionFactory poTransactionExtensionFactory;

    @Transactional(readOnly = true)
    public Page<PoTransactionDTO> search(
            RequestContext context,
            PoTransactionSearch search,
            Pageable pageable
    ) {
        entityReferenceResolver.resolveSearchReferences(context, search);

        Page<PoTransactionDTO> page = poTransactionRepo.search(
                context.getCompanyId(),
                search.getPoHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.isRemainingStock(),
                search.getStatus(),
                pageable
        );

        return bindPage(context, page, pageable);
    }

    private Page<PoTransactionDTO> bindPage(
            RequestContext context,
            Page<PoTransactionDTO> page,
            Pageable pageable
    ) {
        if (page.isEmpty()) {
            return Page.empty(pageable);
        }

        List<PoTransactionDTO> list = new ArrayList<>(page.getContent());

        processBindData(context, list, false);

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Page<PoTransactionDTO> searchRefForGR(
            RequestContext context,
            PoTransactionSearch search,
            Pageable pageable
    ) {
        entityReferenceResolver.resolveSearchReferences(context, search);

        Page<PoTransactionRefProjection> projectionPage = poTransactionRepo.searchRefForGR(
                context.getCompanyId(),
                search.getPoHeaderId(),
                Set.of(search.getItemId()),
                search.getSiteId(),
                search.getWarehouseId(),
                search.isRemainingStock(),
                search.getStatus(),
                pageable
        );

        if (projectionPage.isEmpty()) {
            return Page.empty(pageable);
        }

        List<PoTransactionDTO> list = projectionPage.getContent()
                .stream()
                .map(PoTransactionDTO::buildRef)
                .toList();

        entityReferenceResolver.resolvePoTransactions(context, list);
        bindItemData(context, list);

        return new PageImpl<>(list, pageable, projectionPage.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Page<PoTransactionDTO> searchForGR(RequestContext context, PoTransactionSearch search, Pageable pageable) {
        entityReferenceResolver.resolveSearchReferences(context, search);
        Page<PoTransactionProjection> page = poTransactionRepo.searchForGR(
                context.getCompanyId(),
                search.getPoHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.isRemainingStock(),
                search.getStatus(),
                pageable
        );

        if (page.isEmpty()) {
            return Page.empty(pageable);
        }

        // Convert projection → DTO
        List<PoTransactionDTO> list = page.getContent()
                .stream()
                .map(PoTransactionDTO::toDTORef)
                .toList();

        processBindData(context, list, false);

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    public InfoResponse processSaveV2(
            RequestContext context, Long headerId,
            TransactionRequest<PoTransactionDTO> request
    ) {
        PoHeaderDTO headerDTO = poHeaderService.getById(context, headerId);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, headerDTO.getOrderDate());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(headerDTO.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
        }

        // Xu ly luu du lieu
        Map<Long, List<InfoMessageDTO>> infoMessages = transactionProcessor.process(context, BusinessType.PO.getValue(), headerDTO, request);

        InfoResponse response = InfoResponse.builder().build();
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    /*@Transactional
    public PoTransactionDTO create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        validate(context, null, dto);
        PoHeader poHeader = poHeaderService.findById(context, poHeaderId);
        dto.setCode(generateCode(context, poHeader));
        PoTransaction entity = PoTransaction.create(context, poHeader, dto);
        poTransactionRepo.save(entity);
        return getById(context, entity.getId());
    }*/

    /*@Transactional
    public PoTransactionDTO update(RequestContext context, Long id, PoTransactionDTO dto) {
        PoTransaction entity = findEntityById(context, id);
        validate(context, entity, dto);
        entity.update(context, dto);
        poTransactionRepo.save(entity);
        return getById(context, id);
    }*/

    /*@Transactional
    public void delete(RequestContext context, Long id) {
        PoTransaction entity = getById(context, id);
        PoHeader poHeader = poHeaderService.findById(context, entity.getHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), ApplicationConstants.STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        poTransactionRepo.delete(entity);
    }*/

    @Transactional(readOnly = true)
    public PoTransaction findEntityById(RequestContext context, Long id) {
        return poTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public PoTransactionDTO getById(RequestContext context, Long id) {
        List<PoTransactionDTO> result;
        try (Stream<PoTransactionDTO> stream = poTransactionRepo.getByIds(context.getCompanyId(), Set.of(id))) {
            result = stream.toList();
        }
        if (result.isEmpty()) throw new EntityNotFoundException(PoTransaction.class, id);
        entityReferenceResolver.resolvePoTransactions(context, result);
        return result.getFirst();
    }

    @Transactional(readOnly = true)
    public Stream<PoTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        List<PoTransactionDTO> result;
        try (Stream<PoTransactionDTO> stream = poTransactionRepo.getByIds(context.getCompanyId(), ids)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolvePoTransactions(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByHeader(RequestContext context, Long headerId) {
        try (Stream<PoTransactionProjection> stream = poTransactionRepo.findByHeaderId(context.getCompanyId(), headerId)) {
            List<PoTransactionDTO> result = stream.map(PoTransactionDTO::toDTO).toList();
            entityReferenceResolver.resolvePoTransactions(context, result);
            return result;
        }
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByHeaderId(RequestContext context, Long poHeaderId) {
        try {
            List<PoTransactionDTO> list = getByHeader(context, poHeaderId);
            if (ObjectUtils.isEmpty(list)) {
                return Collections.emptyList();
            }

            processBindData(context, list, false);
            attachExtraFields(context, list);

            return list;
        } catch (Exception e) {
            throw new BusinessException(ValidationCode.data_error_when_query, e.getMessage());
        }
    }

    /**
     * Điểm mở rộng cho Stavian (BE Task 2, xem tasks/todo.md trong repo ui-scm-po) — gắn extData
     * mở rộng cấp dòng PO (override riêng dòng: điểm xuất/nhận, phiên bản/điều khoản thương mại)
     * vào từng dòng khi load PO cho edit. Core tenant: no-op (loadExtraFields trả Map.of()).
     */
    private void attachExtraFields(RequestContext context, List<PoTransactionDTO> list) {
        var ext = poTransactionExtensionFactory.get(context.getCompanyId());
        list.forEach(transaction -> {
            Map<String, Object> extData = ext.loadExtraFields(context, transaction.getId());
            if (!extData.isEmpty()) {
                transaction.setExtData(extData);
            }
        });
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByHeaderCode(RequestContext context, String poHeaderCode) {
        List<PoTransactionDTO> list;
        try (Stream<PoTransactionDTO> stream = poTransactionRepo.getPoTransactionBy(context.getCompanyId(), poHeaderCode, -1)) {
            list = stream.toList();
        }
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list, false);

        return list;
    }

    /*@Transactional
    public void updateQuantityPo(RequestContext context, Map<String, Double> updateByMap) {
        if (ObjectUtils.isEmpty(updateByMap)) {
            return;
        }

        Set<String> codes = updateByMap.keySet();

        List<PoTransaction> transactions = poTransactionRepo
                .findByCompanyIdAndCodeIn(context.getCompanyId(), codes)
                .peek(transaction -> {
                    Double updateQuantity = updateByMap.getOrDefault(transaction.getCode(), 0.0);
                    // transaction.setGrQuantityReceived(updateQuantity);
                    transaction.setModifiedDate(new Instant());
                    transaction.setUpdateBy(context.getRequester());
                })
                .collect(Collectors.toList());

        poTransactionRepo.saveAll(transactions);
    }*/

    /*@Transactional
    public void restoreData(RequestContext context, Set<Long> grTransactionIds) {
        Map<Long, Double> poTransactionByMap = grTransactionRepo
                .findByCompanyIdAndIdIn(context.getCompanyId(), grTransactionIds)
                .collect(Collectors.toMap(
                        GrTransaction::getPoTransactionId,
                        GrTransaction::getQuantity,
                        Double::sum
                ));

        if (ObjectUtils.isEmpty(poTransactionByMap)) {
            return;
        }

        List<PoTransaction> poTransactions = poTransactionRepo
                .findByCompanyIdAndIdIn(context.getCompanyId(), poTransactionByMap.keySet())
                .peek(transaction -> {
                    Double restoreQuantity = poTransactionByMap.getOrDefault(transaction.getId(), 0.0);
                    Double oldQuantityReceived = Optional.ofNullable(transaction.getGrQuantityReceived()).orElse(0.0);
                    transaction.setGrQuantityReceived(oldQuantityReceived - restoreQuantity);
                    transaction.setModifiedDate(new Instant());
                    transaction.setUpdateBy(context.getRequester());
                })
                .collect(Collectors.toList());

        poTransactionRepo.saveAll(poTransactions);
    }*/

    /*@Transactional
    public void updateTransactionReceivedQuantity(RequestContext context, GrTransactionDTO dto) {
        updateTransactionReceivedQuantityInternal(
                context,
                dto.getId(),
                dto.getPoTransactionId(),
                dto.getQuantity(),
                true // Cong them (Khi thuc hien them moi hoac cap nhat)
        );
    }*/

    /*@Transactional
    public void updateTransactionReceivedQuantity(RequestContext context, GrTransaction grTransaction) {
        updateTransactionReceivedQuantityInternal(
                context,
                grTransaction.getId(),
                grTransaction.getPoTransactionId(),
                grTransaction.getQuantity(),
                false // Khong cong them (Khi thuc hien xoa)
        );
    }*/

    /*private void updateTransactionReceivedQuantityInternal(RequestContext context,
                                                           Long id,
                                                           Long poTransactionId,
                                                           Double quantity,
                                                           boolean includeCurrent) {
        Long ignoreId = Optional.ofNullable(id).orElse(-1L);

        Double currentQuantity = grTransactionRepo.sumQuantityReceivedByPoTransactionId(
                context.getCompanyId(), ignoreId, poTransactionId
        );
        double totalReceived = (currentQuantity == null ? 0D : currentQuantity);
        if (includeCurrent) {
            totalReceived += (quantity == null ? 0D : quantity);
        }

        PoTransaction entity = poTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), poTransactionId)
                .orElseThrow(() -> new EntityNotFoundException(PoTransaction.class, poTransactionId));
        entity.setGrQuantityReceived(totalReceived);

        if (entity.getQuantity() < entity.getGrQuantityReceived()) {
            throw new BusinessException(ValidationCode.po_transaction_check_exceed_received_quantity);
        }

        poTransactionRepo.save(entity);
    }*/

    /*public void processTotalAmount(List<PoTransaction> transactions, PoHeader header) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (PoTransaction transaction : transactions) {
            if (ObjectUtils.isNotEmpty(transaction.getTotalAmount())) {
                totalAmount = totalAmount.add(transaction.getTotalAmountAfterTax());
            }
        }
        header.setTotalAmount(totalAmount);
        header.setBaseAmount(totalAmount.multiply(new BigDecimal(header.getExchangeRate().toString())));

        poHeaderRepo.save(header);
    }*/

    public void processBindData(RequestContext context, List<PoTransactionDTO> list, boolean hasRef) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        entityReferenceResolver.resolvePoTransactions(context, list);
        refUsagePoService.enrichPoTransactions(context, list);

        Set<String> itemCodes = new HashSet<>();
        List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();
        list.forEach(dto -> {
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

        Map<String, ItemDTO> itemDTOMap = ObjectUtils.isNotEmpty(itemCodes)
                ? sharedItemAPI.findMapByCodes(context, itemCodes)
                : new HashMap<>();

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context, exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteCode(), item.getWarehouseCode(), item.getItemCode())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOMap.get(dto.getItemCode());
            if (ObjectUtils.isNotEmpty(itemDTO)) {
                dto.setItemCode(itemDTO.getCode());
                dto.setItemName(itemDTO.getName());
                dto.setItemType(itemDTO.getItemType());
                dto.setGoodsGroupCode(itemDTO.getGoodsGroupCode());
                if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                    dto.setUnitBase(itemDTO.getUnit());
                }
            }

            String key = StringUtils.buildMultiKey(dto.getSiteCode(), dto.getWarehouseCode(), dto.getItemCode());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);

            // Gia tri quy doi
            BigDecimal rate = BigDecimal.ONE;
            if (!Objects.equals(dto.getUnit(), dto.getUnitBase()) && ObjectUtils.isNotEmpty(infoExchanges)) {
                InfoExchangeDTO exchangeDTO = infoExchanges.stream().filter(o -> Objects.equals(dto.getUnit(), o.getUnit())).findFirst().orElse(null);
                rate = ObjectUtils.isNotEmpty(exchangeDTO) && ObjectUtils.isNotEmpty(exchangeDTO.getRate()) ? exchangeDTO.getRate() : BigDecimal.ONE;
            }
            dto.setRate(rate);
            dto.setBaseQuantity(dto.getQuantity().multiply(rate));
        });
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id, PoTransactionDTO dto
    ) {
        if (ObjectUtils.isEmpty(dto.getItemCode())) {
            handleInfoMessages(
                    showError, infoMessages, id, "item",
                    ValidationCode.po_transaction_not_blank_item
            );
        }
        if (ObjectUtils.isEmpty(dto.getSiteCode())) {
            handleInfoMessages(
                    showError, infoMessages, id, "site",
                    ValidationCode.po_transaction_not_blank_site
            );
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseCode())) {
            handleInfoMessages(
                    showError, infoMessages, id, "warehouse",
                    ValidationCode.po_transaction_not_blank_warehouse
            );
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            handleInfoMessages(
                    showError, infoMessages, id, "unit",
                    ValidationCode.po_transaction_not_blank_unit
            );
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            handleInfoMessages(
                    showError, infoMessages, id, "quantity",
                    ValidationCode.po_transaction_not_blank_quantity
            );
        }
    }

    private void bindItemData(
            RequestContext context,
            List<PoTransactionDTO> list
    ) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        Set<String> itemCodes = list.stream()
                .map(PoTransactionDTO::getItemCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(itemCodes)) {
            return;
        }

        Map<String, ItemDTO> itemDTOMap = ObjectUtils.isNotEmpty(itemCodes)
                ? sharedItemAPI.findMapByCodes(context, itemCodes)
                : null;

        if (ObjectUtils.isEmpty(itemDTOMap)) {
            return;
        }

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOMap.get(dto.getItemCode());

            if (ObjectUtils.isEmpty(itemDTO)) {
                return;
            }

            dto.setItemCode(itemDTO.getCode());
            dto.setItemName(itemDTO.getName());
            dto.setItemType(itemDTO.getItemType());
            dto.setGoodsGroupCode(itemDTO.getGoodsGroupCode());

            if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                dto.setUnitBase(itemDTO.getUnit());
            }
        });
    }

    private Set<String> resolveSearchItemCodes(
            RequestContext context,
            PoTransactionSearch search
    ) {
        final Set<String> defaultValue = Set.of("#");

        Set<Long> itemIds = poTransactionRepo.getItemIdsByHeaderId(
                context.getCompanyId(),
                search.getPoHeaderId()
        );

        if (ObjectUtils.isEmpty(itemIds)) {
            return defaultValue;
        }

        String itemType = Optional.ofNullable(search.getItemType())
                .map(String::toLowerCase)
                .orElse(null);

        if (!Objects.equals(ApplicationConstants.ItemType.item.getValue(), itemType)) {
            return entityReferenceResolver.getItemsMapByIds(context, itemIds).values().stream()
                    .map(ItemDTO::getCode).collect(Collectors.toSet());
        }

        Collection<ItemDTO> itemDTOs = entityReferenceResolver.getItemsMapByIds(context, itemIds).values();

        Set<String> filterItemCodes = itemDTOs.stream()
                .filter(o -> ApplicationConstants.ItemType.item.getValue()
                        .equalsIgnoreCase(o.getItemType()))
                .map(ItemDTO::getCode)
                .collect(Collectors.toSet());

        return ObjectUtils.isEmpty(filterItemCodes) ? defaultValue : filterItemCodes;
    }

    @Override
    protected List<PoTransactionDTO> listByHeaderIds(RequestContext context, String siteCode, Set<Long> headerIds) {
        if (ObjectUtils.isEmpty(headerIds)) {
            return Collections.emptyList();
        }
        Long siteId = entityReferenceResolver.resolveSiteFilterId(context, siteCode, -1L);
        List<PoTransactionDTO> result = poTransactionRepo.getListDataByHeaderIds(context.getCompanyId(), siteId, headerIds, true)
                .map(PoTransactionDTO::toDTORef).toList();
        entityReferenceResolver.resolvePoTransactions(context, result);
        return result;
    }

    @Override
    protected List<PoTransactionDTO> listByTransactionIds(RequestContext context, String siteCode, Set<Long> transactionIds) {
        if (ObjectUtils.isEmpty(transactionIds)) {
            return Collections.emptyList();
        }
        Long siteId = entityReferenceResolver.resolveSiteFilterId(context, siteCode, -1L);
        List<PoTransactionDTO> result = poTransactionRepo.getListDataByTransactionIds(context.getCompanyId(), siteId, transactionIds, true)
                .map(PoTransactionDTO::toDTORef).toList();
        entityReferenceResolver.resolvePoTransactions(context, result);
        return result;
    }

    @Override
    protected Long getId(PoTransactionDTO dto) {
        return dto.getId();
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getListByForGR(RequestContext context, SiteRequest siteRequest) {
        List<PoTransactionDTO> list = super.getListByBase(context, siteRequest);

        String itemType = ObjectUtils.isNotEmpty(siteRequest.getItemType()) ? siteRequest.getItemType().toLowerCase() : siteRequest.getItemType();

        Set<String> allowItemTypes = Set.of(ApplicationConstants.ItemType.item.getValue(), ApplicationConstants.ItemType.tools_equipment.getValue());
        if (allowItemTypes.contains(itemType)) {
            Set<String> itemCodes = list.stream().map(PoTransactionDTO::getItemCode).collect(Collectors.toSet());
            List<ItemDTO> itemDTOs = sharedItemAPI.findByCodes(context, itemCodes);
            Set<String> filterItemCodes = itemDTOs.stream()
                    .filter(o -> ObjectUtils.isNotEmpty(o.getItemType())
                            && allowItemTypes.contains(o.getItemType().toLowerCase()))
                    .map(ItemDTO::getCode)
                    .collect(Collectors.toSet());
            list = list.stream().filter(o -> filterItemCodes.contains(o.getItemCode())).toList();
        }

        processBindData(context, list, true);
        return list;
    }

}
