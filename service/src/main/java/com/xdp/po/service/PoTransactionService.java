package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.projection.PoTransactionProjection;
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
    public Page<PoTransactionDTO> search(RequestContext context, PoTransactionSearch search, Pageable pageable) {
        final Set<Long> defaultValue = Set.of(-1L);

        // Lay du lieu la Hang hoa vat tu
        Set<Long> itemIds = poTransactionRepo.getItemIdsByHeaderId(
                context.getCompanyId(),
                search.getPoHeaderId()
        );

        String itemType = ObjectUtils.isNotEmpty(search.getItemType()) ? search.getItemType().toLowerCase() : search.getItemType();
        if (Objects.equals(ApplicationConstants.ItemType.ITEM.getValue(), itemType)) {
            List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);
            Set<Long> filterItemIds = itemDTOs.stream()
                    .filter(o -> ApplicationConstants.ItemType.ITEM.getValue().equalsIgnoreCase(o.getItemType()))
                    .map(XDPBaseDTO::getId)
                    .collect(Collectors.toSet());
            search.setItemIds(ObjectUtils.isEmpty(filterItemIds) ? defaultValue : filterItemIds);
        } else if (ObjectUtils.isEmpty(itemIds)) {
            search.setItemIds(defaultValue);
        } else {
            search.setItemIds(itemIds);
        }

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

        if (page.isEmpty()) {
            return Page.empty(pageable);
        }

        List<PoTransactionDTO> list = page.getContent();

        processBindData(context, list, false);

        return new PageImpl<>(list, pageable, page.getTotalElements());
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

    /*@Transactional
    public InfoResponse processSave(RequestContext context, Long poHeaderId, TransactionRequest<PoTransactionDTO> request) {
        InfoResponse response = InfoResponse.builder().error(false).build();

        boolean showError = request.isShowError();
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        PoHeader poHeader = poHeaderService.findById(context, poHeaderId);

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), ApplicationConstants.STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
            // throw new BusinessException(ValidationCode.not_support_state);
        }

        Set<Long> deleteIds = request.getDeleteIds();
        List<PoTransactionDTO> DTOs = request.getTransactions();

        if (ObjectUtils.isEmpty(DTOs) && ObjectUtils.isEmpty(deleteIds)) {
            throw new BusinessException(ValidationCode.request_required);
        }

        // Du lieu dang su dung cua PR
        Map<String, Double> updateQuantityPRByMap = new HashMap<>();

        // Lay du lieu ItemDTO
        List<ItemDTO> itemDTOs = sharedItemAPI.getByIds(context.getCompanyId(), context.getRequester(), List.of(-1L));
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                : new HashMap<>();

        // Lay du lieu hien tai
        Map<Long, PoTransaction> existTransactionByMap = new HashMap<>();
        poTransactionRepo.getPoTransactionBy(context.getCompanyId(), poHeaderId, deleteIds)
                .forEach(transaction -> {
                    ItemDTO itemDTO = itemDTOByMap.get(transaction.getItemId());

                    // Quy doi so luong
                    Double baseQuantity = transaction.getQuantity();
                    if (!Objects.equals(itemDTO.getUnit(), transaction.getUnit())) {
                        Map<String, Double> itemExchangeByMap = UnitConverter.convertAll(itemDTO, transaction.getUnit(), transaction.getQuantity());
                        baseQuantity = itemExchangeByMap.get(itemDTO.getUnit());

                        // Kiem tra du lieu quy doi
                        if (baseQuantity == null || baseQuantity == 0) {
                            handleInfoMessages(
                                    showError, infoMessages, transaction.getId(), "quantity",
                                    ValidationCode.po_transaction_not_found_quantity_exchange
                            );
                            return;
                        }
                    }

                    // Du lieu dang dung hien tai cua PR trong PO
                    updateQuantityPRByMap.merge(transaction.getPrTransactionCode(), baseQuantity, Double::sum);

                    existTransactionByMap.put(transaction.getId(), transaction);
                });

        // Lay du lieu o noi khac
        Set<Long> ignoreIds = ObjectUtils.isNotEmpty(existTransactionByMap.keySet()) ? existTransactionByMap.keySet() : Set.of(-1L);
        poTransactionRepo.getPoTransactionBy(context.getCompanyId(), updateQuantityPRByMap.keySet(), ignoreIds)
                .forEach(transaction -> {
                    Long itemId = transaction.getItemId();

                    ItemDTO itemDTO = itemDTOByMap.get(itemId);

                    // Quy doi so luong
                    Double baseQuantity = transaction.getQuantity();
                    if (!Objects.equals(itemDTO.getUnit(), transaction.getUnit())) {
                        Map<String, Double> itemExchangeByMap = UnitConverter.convertAll(itemDTO, transaction.getUnit(), transaction.getQuantity());
                        baseQuantity = itemExchangeByMap.get(itemDTO.getUnit());

                        // Kiem tra du lieu quy doi
                        if (baseQuantity == null || baseQuantity == 0) {
                            handleInfoMessages(
                                    showError, infoMessages, transaction.getId(), "quantity",
                                    ValidationCode.po_transaction_not_found_quantity_exchange
                            );
                            return;
                        }
                    }

                    updateQuantityPRByMap.merge(transaction.getPrTransactionCode(), baseQuantity, Double::sum);
                });

        // Du lieu map cua GR
        Map<Long, PrTransaction> prTransactionByMap = new HashMap<>();
        // Map code → itemId (Phuc vu quy doi ve cho PR)
        Map<String, ItemBaseDTO> itemBaseDTOByMap = new HashMap<>();

        // Thong tin PR
        prTransactionRepo.findByCompanyIdAndCodeIn(context.getCompanyId(), updateQuantityPRByMap.keySet())
                .forEach(transaction -> {
                    prTransactionByMap.put(transaction.getId(), transaction);

                    ItemBaseDTO itemBaseDTO = ItemBaseDTO.builder()
                            .itemId(transaction.getItemId())
                            .unit(transaction.getUnit())
                            .quantity(transaction.getQuantity())
                            .build();
                    itemBaseDTOByMap.put(transaction.getCode(), itemBaseDTO);
                });

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            poHeaderService.calculateTotalAmount(context, poHeader, deleteIds);
            poTransactionRepo.deleteByCompanyIdAndIdIn(context.getCompanyId(), deleteIds);

            if (ObjectUtils.isNotEmpty(updateQuantityPRByMap)) {
                Map<String, Double> convertedMap = UnitConverter.convertToBaseQuantity(updateQuantityPRByMap, itemBaseDTOByMap, itemDTOByMap);
                prTransactionService.updateQuantityPr(context, convertedMap);
            }
        }

        if (ObjectUtils.isEmpty(DTOs)) {
            return response;
        }

        Set<Long> prHeaderIds = new HashSet<>();
        Set<Long> prTransactionIds = new HashSet<>();

        // Lay ra tat ca PrHeaderId, PrTransactionId de validate
        DTOs.forEach(dto -> {
            Optional.ofNullable(dto.getPrHeaderId()).ifPresent(prHeaderIds::add);
            Optional.ofNullable(dto.getPrTransactionId()).ifPresent(prTransactionIds::add);
        });

        // Lay du lieu PrHeader theo prHeaderIds
        Map<Long, PrHeaderDTO> prHeaderDTOByMap = prHeaderRepo.getByIds(context.getCompanyId(), prHeaderIds)
                .collect(Collectors.toMap(PrHeaderDTO::getId, header -> header));

        // Lay du lieu PrTransaction theo prTransactionIds
        prTransactionRepo.getPrTransactionBy(context.getCompanyId(), prTransactionIds, prTransactionByMap.keySet())
                .forEach(transaction -> {
                    prTransactionByMap.put(transaction.getId(), transaction);

                    ItemBaseDTO itemBaseDTO = ItemBaseDTO.builder()
                            .itemId(transaction.getItemId())
                            .unit(transaction.getUnit())
                            .quantity(transaction.getQuantity())
                            .build();
                    itemBaseDTOByMap.put(transaction.getCode(), itemBaseDTO);
                });

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau

        Map<String, Double> updatePRByMap = new HashMap<>();

        DTOs.forEach(dto -> {
            Long newId = SnowflakeId.getInstance().nextId();
            Long id = Optional.ofNullable(dto.getId()).orElse(newId);
            dto.setCheckId(id);
            if (id < 0) {
                dto.setId(newId);
            }

            double oldQuantity = 0.0;
            String oldUnit = null;
            Long oldItemId = null;

            PrHeaderDTO prHeaderDTO = prHeaderDTOByMap.get(dto.getPrHeaderId());
            if (ObjectUtils.isEmpty(prHeaderDTO)) {
                handleInfoMessages(
                        showError, infoMessages, id, "prHeader",
                        ValidationCode.pr_header_not_found
                );
            }

            PrTransaction prTransaction = prTransactionByMap.getOrDefault(dto.getPrTransactionId(), new PrTransaction());
            if (ObjectUtils.isEmpty(prTransaction.getId())) {
                handleInfoMessages(
                        showError, infoMessages, id, "prTransaction",
                        ValidationCode.pr_transaction_not_found
                );
            }

            // Validate du lieu
            validateConfirm(showError, infoMessages, id, dto);

            PoTransaction transaction = existTransactionByMap.get(id);
            if (ObjectUtils.isEmpty(transaction)) {
                dto.setCode(generateCode(context, poHeader));
                dto.setPrTransactionId(prTransaction.getId());
                dto.setPrTransactionCode(prTransaction.getCode());
                dto.setOrgId(prHeaderDTO.getOrgId());
                transaction = PoTransaction.create(context, poHeaderId, dto);
            } else {
                oldItemId = transaction.getItemId();
                oldUnit = transaction.getUnit();
                oldQuantity = transaction.getQuantity();
                transaction.update(context, dto);
            }

            // Hang hoa trong lenh nhap
            String prUnit = prTransaction.getUnit();
            double prQuantity = prTransaction.getQuantity();
            ItemDTO prItemDTO = itemDTOByMap.getOrDefault(prTransaction.getItemId(), new ItemDTO());
            Map<String, Double> prItemExchangeByMap = UnitConverter.convertAll(prItemDTO, prUnit, prQuantity);
            double basePrQuantity = prItemExchangeByMap.getOrDefault(prItemDTO.getUnit(), 0.0);

            // Hang hoa cu
            double baseOldQuantity = 0.0;
            ItemDTO oldItemDTO = itemDTOByMap.get(oldItemId);
            if (oldQuantity > 0 && ObjectUtils.isNotEmpty(oldItemDTO)) {
                Map<String, Double> oldItemExchangeByMap = UnitConverter.convertAll(oldItemDTO, oldUnit, oldQuantity);
                baseOldQuantity = oldItemExchangeByMap.getOrDefault(oldItemDTO.getUnit(), 0.0);
            }

            // Hang hoa moi
            ItemDTO newItemDTO = itemDTOByMap.get(dto.getItemId());
            double baseNewQuantity = 0.0;
            if (ObjectUtils.isNotEmpty(newItemDTO)) {
                Map<String, Double> newItemExchangeByMap = UnitConverter.convertAll(newItemDTO, dto.getUnit(), dto.getQuantity());
                baseNewQuantity = newItemExchangeByMap.getOrDefault(newItemDTO.getUnit(), 0.0);
            } else {
                handleInfoMessages(
                        showError, infoMessages, id, "item",
                        ValidationCode.pr_transaction_not_blank_item_id
                );
            }

            // Xu ly Update Quantity cho Lenh xuat kho DO
            ValidateUtils.validateAndUpdateQuantity(
                    showError,
                    infoMessages,
                    id,
                    transaction.getPrTransactionCode(),
                    baseNewQuantity,
                    baseOldQuantity,
                    basePrQuantity,
                    updateQuantityPRByMap,
                    updatePRByMap,
                    null
            );

            // Cap nhap du lieu giao dich
            existTransactionByMap.put(transaction.getId(), transaction);
        });

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
            return response;
        }

        List<PoTransaction> processEntities = existTransactionByMap.values().stream().toList();

        // Xu ly tong tien
        processTotalAmount(processEntities, poHeader);

        poTransactionRepo.saveAll(processEntities);

        if (ObjectUtils.isNotEmpty(updatePRByMap)) {
            Map<String, Double> convertedMap = UnitConverter.convertToBaseQuantity(updatePRByMap, itemBaseDTOByMap, itemDTOByMap);
            prTransactionService.updateQuantityPr(context, convertedMap);
        }

        return response;
    }*/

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
                    transaction.setModifiedDate(new Date());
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
                    transaction.setModifiedDate(new Date());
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

    private void processBindData(RequestContext context, List<PoTransactionDTO> list, boolean hasRef) {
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
                if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                    dto.setUnitBase(itemDTO.getUnit());
                }
            }

            String key = StringUtils.buildMultiKey(dto.getSiteId(), dto.getWarehouseId(), dto.getItemId());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);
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

    @Override
    protected List<PoTransactionDTO> listByHeaderIds(RequestContext context, Long siteId, Set<Long> headerIds) {
        if (ObjectUtils.isEmpty(headerIds)) {
            return Collections.emptyList();
        }
        return poTransactionRepo.getListDataByHeaderIds(context.getCompanyId(), context.getRequester(), siteId, headerIds, true)
                .map(PoTransactionDTO::toDTORef)
                .toList();
    }

    @Override
    protected List<PoTransactionDTO> listByTransactionIds(RequestContext context, Long siteId, Set<Long> transactionIds) {
        if (ObjectUtils.isEmpty(transactionIds)) {
            return Collections.emptyList();
        }
        return poTransactionRepo.getListDataByTransactionIds(context.getCompanyId(), context.getRequester(), siteId, transactionIds, true)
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
        if (Objects.equals(ApplicationConstants.ItemType.ITEM.getValue(), itemType)) {
            Set<Long> itemIds = list.stream().map(PoTransactionDTO::getItemId).collect(Collectors.toSet());
            List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);
            Set<Long> filterItemIds = itemDTOs.stream()
                    .filter(o -> ApplicationConstants.ItemType.ITEM.getValue().equalsIgnoreCase(o.getItemType()))
                    .map(XDPBaseDTO::getId)
                    .collect(Collectors.toSet());
            list = list.stream().filter(o -> filterItemIds.contains(o.getItemId())).toList();
        }

        processBindData(context, list, true);
        return list;
    }

}
