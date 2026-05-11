package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.dto.projection.PoTransactionRefProjection;
import com.xdp.po.dto.search.PoTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrHeader;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.base.BaseTransactionService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.XDPBaseDTO;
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

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.STATUS_NEW;
import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PoTransactionService extends BaseTransactionService<PoTransactionDTO> {

    // final PoHeaderRepo poHeaderRepo;
    final PoTransactionRepo poTransactionRepo;
    // final PrHeaderRepo prHeaderRepo;
    // final PrTransactionRepo prTransactionRepo;
    final GrTransactionRepo grTransactionRepo;

    final SupportService supportService;
    final PrHeaderService prHeaderService;
    // final PrTransactionService prTransactionService;
    final PoHeaderService poHeaderService;

    final TransactionProcessor transactionProcessor;

    final ItemClient itemClient;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;

    @Transactional(readOnly = true)
    public Page<PoTransactionDTO> search(
            RequestContext context,
            PoTransactionSearch search,
            Pageable pageable
    ) {
        search.setItemIds(resolveSearchItemIds(context, search));

        Page<PoTransactionDTO> page = poTransactionRepo.search(
                context.getCompanyId(),
                search.getPoHeaderId(),
                search.getItemIds(),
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
        Set<Long> resolvedItemIds = resolveSearchItemIds(context, search);

        Page<PoTransactionRefProjection> projectionPage = poTransactionRepo.searchRefForGR(
                context.getCompanyId(),
                search.getPoHeaderId(),
                resolvedItemIds,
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

        bindItemData(context, list);

        return new PageImpl<>(list, pageable, projectionPage.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Page<PoTransactionDTO> searchForGR(RequestContext context, PoTransactionSearch search, Pageable pageable) {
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

    @Transactional
    public PoTransaction create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        validate(context, null, dto);
        PoHeader poHeader = poHeaderService.findById(context, poHeaderId);
        dto.setCode(generateCode(context, poHeader));
        PoTransaction entity = PoTransaction.create(context, poHeader, dto);
        return poTransactionRepo.save(entity);
    }

    @Transactional
    public PoTransaction update(RequestContext context, Long id, PoTransactionDTO dto) {
        PoTransaction entity = getById(context, id);
        validate(context, entity, dto);
        entity.update(context, dto);
        return poTransactionRepo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        PoTransaction entity = getById(context, id);
        PoHeader poHeader = poHeaderService.findById(context, entity.getHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), ApplicationConstants.STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        poTransactionRepo.delete(entity);
    }

    @Transactional(readOnly = true)
    public PoTransaction getById(RequestContext context, Long id) {
        return poTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByHeader(RequestContext context, Long headerId) {
        try (Stream<PoTransactionProjection> stream = poTransactionRepo.findByHeaderId(context.getCompanyId(), headerId)) {
            return stream.map(PoTransactionDTO::toDTO).toList();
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

            return list;
        } catch (Exception e) {
            throw new BusinessException(ValidationCode.data_error_when_query, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByHeaderCode(RequestContext context, String poHeaderCode) {
        List<PoTransactionDTO> list = poTransactionRepo.getPoTransactionBy(context.getCompanyId(), poHeaderCode, -1).toList();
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
        header.setBaseAmount(totalAmount.multiply(BigDecimal.valueOf(header.getExchangeRate())));

        poHeaderRepo.save(header);
    }*/

    public void processBindData(RequestContext context, List<PoTransactionDTO> list, boolean hasRef) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        Set<Long> itemIds = new HashSet<>();
        List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();
        list.forEach(dto -> {
            if (hasRef) {
                // Bind du lieu cho FE do phai tu gan lai
                dto.setRefHeaderCode(dto.getHeaderCode());
                dto.setRefCode(dto.getCode());
                dto.setRefId(dto.getId());
            }
            if (ObjectUtils.isNotEmpty(dto.getItemId())) {
                itemIds.add(dto.getItemId());
            }

            InfoExchangeDTO infoExchangeDTO = InfoExchangeDTO.builder()
                    .siteId(dto.getSiteId())
                    .warehouseId(dto.getWarehouseId())
                    .itemId(dto.getItemId())
                    .build();
            exchangeDTOs.add(infoExchangeDTO);
        });

        List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                : new HashMap<>();

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context, exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteId(), item.getWarehouseId(), item.getItemId())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOByMap.get(dto.getItemId());
            if (ObjectUtils.isNotEmpty(itemDTO)) {
                dto.setItemCode(itemDTO.getCode());
                dto.setItemName(itemDTO.getName());
                dto.setItemType(itemDTO.getItemType());
                dto.setGoodsGroupCode(itemDTO.getGoodsGroupCode());
                if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                    dto.setUnitBase(itemDTO.getUnit());
                }
            }

            String key = StringUtils.buildMultiKey(dto.getSiteId(), dto.getWarehouseId(), dto.getItemId());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);

            // Gia tri quy doi
            double rate = 1;
            if (!Objects.equals(dto.getUnit(), dto.getUnitBase()) && ObjectUtils.isNotEmpty(infoExchanges)) {
                InfoExchangeDTO exchangeDTO = infoExchanges.stream().filter(o -> Objects.equals(dto.getUnit(), o.getUnit())).findFirst().orElse(null);
                rate = ObjectUtils.isNotEmpty(exchangeDTO) && ObjectUtils.isNotEmpty(exchangeDTO.getRate()) ? exchangeDTO.getRate() : 1.0;
            }
            dto.setRate(rate);
            dto.setBaseQuantity(dto.getQuantity() * rate);
        });
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id, PoTransactionDTO dto
    ) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "item",
                    ValidationCode.po_transaction_not_blank_item_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "site",
                    ValidationCode.po_transaction_not_blank_site_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "warehouse",
                    ValidationCode.po_transaction_not_blank_warehouse_id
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

    private void validate(RequestContext context, PoTransaction entity, PoTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getRefHeaderCode())) {
            throw new BusinessException(ValidationCode.po_transaction_not_blank_pr_header_id);
        } else {
            PrHeader header = prHeaderService.findByCode(context, dto.getRefHeaderCode());
            dto.setRefHeaderCode(header.getCode());
        }

        if (ObjectUtils.isNotEmpty(entity)) {
            dto.setId(entity.getId());

            if (ObjectUtils.isEmpty(dto.getHeaderId())) {
                throw new BusinessException(ValidationCode.po_transaction_not_blank_po_header_id);
            } else {
                PoHeader header = poHeaderService.findById(context, dto.getHeaderId());
                dto.setHeaderCode(header.getCode());
            }

            if (!Objects.equals(entity.getHeaderId(), dto.getHeaderId())) {
                throw new BusinessException(ValidationCode.po_transaction_not_change_po_header_id);
            }
            if (!Objects.equals(entity.getRefHeaderCode(), dto.getRefHeaderCode())) {
                throw new BusinessException(ValidationCode.po_transaction_not_change_pr_header_id);
            }
            if (!Objects.equals(entity.getRefId(), dto.getRefId())) {
                throw new BusinessException(ValidationCode.po_transaction_not_change_pr_transaction_id);
            }
        }

        validateBase(dto);
    }

    private void validate(PoTransactionDTO dto) {
        validateBase(dto);
    }

    private void validateBase(PoTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ValidationCode.po_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            throw new BusinessException(ValidationCode.po_transaction_not_blank_site_id);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            throw new BusinessException(ValidationCode.po_transaction_not_blank_warehouse_id);
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            throw new BusinessException(ValidationCode.po_transaction_not_blank_unit);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ValidationCode.po_transaction_not_blank_quantity);
        }
    }

    public String generateCode(RequestContext context, PoHeader header) {
        return supportService.generateCode(
                context,
                ApplicationConstants.EntityType.po_transaction,
                Map.of(ApplicationConstants.GenCodeType.PO_HEADER.getValue(), header.getCode())
        );
    }

    private void bindItemData(
            RequestContext context,
            List<PoTransactionDTO> list
    ) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        Set<Long> itemIds = list.stream()
                .map(PoTransactionDTO::getItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(itemIds)) {
            return;
        }

        List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);

        if (ObjectUtils.isEmpty(itemDTOs)) {
            return;
        }

        Map<Long, ItemDTO> itemDTOMap = itemDTOs.stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(
                        ItemDTO::getId,
                        Function.identity(),
                        (oldValue, newValue) -> oldValue
                ));

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOMap.get(dto.getItemId());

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

    private Set<Long> resolveSearchItemIds(
            RequestContext context,
            PoTransactionSearch search
    ) {
        final Set<Long> defaultValue = Set.of(-1L);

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
            return itemIds;
        }

        List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);

        Set<Long> filterItemIds = itemDTOs.stream()
                .filter(o -> ApplicationConstants.ItemType.item.getValue()
                        .equalsIgnoreCase(o.getItemType()))
                .map(XDPBaseDTO::getId)
                .collect(Collectors.toSet());

        return ObjectUtils.isEmpty(filterItemIds) ? defaultValue : filterItemIds;
    }

    @Override
    protected List<PoTransactionDTO> listByHeaderIds(RequestContext context, Long siteId, Set<Long> headerIds) {
        if (ObjectUtils.isEmpty(headerIds)) {
            return Collections.emptyList();
        }
        return poTransactionRepo.getListDataByHeaderIds(context.getCompanyId(), siteId, headerIds, true)
                .map(PoTransactionDTO::toDTORef)
                .toList();
    }

    @Override
    protected List<PoTransactionDTO> listByTransactionIds(RequestContext context, Long siteId, Set<Long> transactionIds) {
        if (ObjectUtils.isEmpty(transactionIds)) {
            return Collections.emptyList();
        }
        return poTransactionRepo.getListDataByTransactionIds(context.getCompanyId(), siteId, transactionIds, true)
                .map(PoTransactionDTO::toDTORef)
                .toList();
    }

    @Override
    protected Long getId(PoTransactionDTO dto) {
        return dto.getId();
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getListByForGR(RequestContext context, SiteRequest siteRequest) {
        List<PoTransactionDTO> list = super.getListByBase(context, siteRequest);

        String itemType = ObjectUtils.isNotEmpty(siteRequest.getItemType()) ? siteRequest.getItemType().toLowerCase() : siteRequest.getItemType();
        if (Objects.equals(ApplicationConstants.ItemType.item.getValue(), itemType)) {
            Set<Long> itemIds = list.stream().map(PoTransactionDTO::getItemId).collect(Collectors.toSet());
            List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);
            Set<Long> filterItemIds = itemDTOs.stream()
                    .filter(o -> ApplicationConstants.ItemType.item.getValue().equalsIgnoreCase(o.getItemType()))
                    .map(XDPBaseDTO::getId)
                    .collect(Collectors.toSet());
            list = list.stream().filter(o -> filterItemIds.contains(o.getItemId())).toList();
        }

        processBindData(context, list, true);
        return list;
    }

}
