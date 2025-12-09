package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.dto.search.GrTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.service.base.BaseTransactionService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.StringUtils;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.request.SiteRequest;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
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

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrTransactionService extends BaseTransactionService<GrTransactionDTO> {

    final GrHeaderRepo grHeaderRepo;
    final GrTransactionRepo grTransactionRepo;
    final GrTransactionCustomRepo grTransactionCustomRepo;
    // final PoHeaderRepo poHeaderRepo;
    // final PoTransactionRepo poTransactionRepo;

    final SupportService supportService;
    final GrHeaderService grHeaderService;
    final PoHeaderService poHeaderService;
    // final PoTransactionService poTransactionService;

    final TransactionProcessor transactionProcessor;

    final ItemClient itemClient;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;

    @Transactional(readOnly = true)
    public Page<GrTransactionDTO> search(RequestContext context, GrTransactionSearch search, Pageable pageable) {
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

        InfoResponse response = InfoResponse.builder().build();
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    /*@Transactional
    public InfoResponse processSave(RequestContext context, Long grHeaderId, TransactionRequest<GrTransactionDTO> request) {
        Long cid = context.getCompanyId();

        InfoResponse response = InfoResponse.builder().error(false).build();

        boolean showError = request.isShowError();
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        GrHeader grHeader = grHeaderService.findById(context, grHeaderId);

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(grHeader.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
            // throw new BusinessException(ValidationCode.not_support_state);
        }

        Set<Long> deleteIds = request.getDeleteIds();
        List<GrTransactionDTO> DTOs = request.getTransactions();

        if (ObjectUtils.isEmpty(DTOs) && ObjectUtils.isEmpty(deleteIds)) {
            throw new BusinessException(ValidationCode.request_required);
        }

        // Du lieu dang su dung cua PO
        Map<String, Double> updateQuantityPOByMap = new HashMap<>();

        // Lay du lieu ItemDTO
        List<ItemDTO> itemDTOs = sharedItemAPI.getByIds(context.getCompanyId(), context.getRequester(), List.of(-1L));
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                : new HashMap<>();

        // Lay du lieu hien tai
        Set<Long> existTransactionIds = new HashSet<>();
        Map<String, GrTransaction> existTransactionCodeByMap = new HashMap<>();
        grTransactionRepo.getGrTransactionBy(context.getCompanyId(), grHeaderId, deleteIds)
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
                                    ValidationCode.gr_transaction_not_found_quantity_exchange
                            );
                            return;
                        }
                    }

                    // Du lieu dang dung hien tai cua PO trong GR
                    updateQuantityPOByMap.merge(transaction.getPoTransactionCode(), baseQuantity, Double::sum);

                    existTransactionIds.add(transaction.getId());

                    String key = StringUtils.buildMultiKey(transaction.getPoHeaderId(), transaction.getPoTransactionId());
                    existTransactionCodeByMap.put(key, transaction);
                });

        // Lay du lieu o noi khac
        Set<Long> ignoreIds = ObjectUtils.isNotEmpty(existTransactionIds) ? existTransactionIds : Set.of(-1L);
        grTransactionRepo.getGrTransactionBy(context.getCompanyId(), updateQuantityPOByMap.keySet(), ignoreIds)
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
                                    ValidationCode.gr_transaction_not_found_quantity_exchange
                            );
                            return;
                        }
                    }

                    updateQuantityPOByMap.merge(transaction.getPoTransactionCode(), baseQuantity, Double::sum);

                    String key = StringUtils.buildMultiKey(transaction.getPoHeaderId(), transaction.getPoTransactionId());
                    existTransactionCodeByMap.put(key, transaction);
                });

        Set<Long> poTransactionIds = new HashSet<>();
        // Du lieu map cua PO
        Map<Long, PoTransaction> poTransactionByMap = new HashMap<>();
        // Map code → itemId (Phuc vu quy doi ve cho PO)
        Map<String, ItemBaseDTO> itemBaseDTOByMap = new HashMap<>();

        // Thong tin PO
        poTransactionRepo.findByCompanyIdAndCodeIn(context.getCompanyId(), updateQuantityPOByMap.keySet())
                .forEach(transaction -> {
                    poTransactionIds.add(transaction.getId());
                    poTransactionByMap.put(transaction.getId(), transaction);

                    ItemBaseDTO itemBaseDTO = ItemBaseDTO.builder()
                            .itemId(transaction.getItemId())
                            .unit(transaction.getUnit())
                            .quantity(transaction.getQuantity())
                            .build();
                    itemBaseDTOByMap.put(transaction.getCode(), itemBaseDTO);
                });

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            // poTransactionService.restoreData(context, deleteIds);
            grHeaderService.calculateTotalAmount(context, grHeader, deleteIds);
            grTransactionRepo.deleteByCompanyIdAndIdIn(cid, deleteIds);

            if (ObjectUtils.isNotEmpty(updateQuantityPOByMap)) {
                Map<String, Double> convertedMap = UnitConverter.convertToBaseQuantity(updateQuantityPOByMap, itemBaseDTOByMap, itemDTOByMap);
                poTransactionService.updateQuantityPo(context, convertedMap);
            }
        }

        if (ObjectUtils.isEmpty(DTOs)) {
            return response;
        }

        List<GrTransactionDTO> processDTOs = new ArrayList<>();
        // List<PoTransaction> poTransactions = new ArrayList<>();
        Set<Long> findPoHeaderIds = new HashSet<>();
        Set<Long> poHeaderIds = new HashSet<>();

        // Lay ra tat ca PoHeaderId, PoTransactionId de validate
        DTOs.forEach(dto -> {
            Optional.ofNullable(dto.getPoHeaderId()).ifPresent(poHeaderIds::add);

            if ("HEADER".equalsIgnoreCase(dto.getType())) {
                findPoHeaderIds.add(dto.getPoHeaderId());
            } else {
                Optional.ofNullable(dto.getPoTransactionId()).ifPresent(poTransactionIds::add);
                processDTOs.add(dto);
            }
        });

        // Lay du lieu PoTransaction theo poTransactionIds
        poTransactionRepo.getPoTransactionByIds(context.getCompanyId(), poTransactionIds)
                .forEach(transaction -> {
                    poTransactionIds.add(transaction.getId());
                    poTransactionByMap.put(transaction.getId(), transaction);

                    ItemBaseDTO itemBaseDTO = ItemBaseDTO.builder()
                            .itemId(transaction.getItemId())
                            .unit(transaction.getUnit())
                            .quantity(transaction.getQuantity())
                            .build();
                    itemBaseDTOByMap.put(transaction.getCode(), itemBaseDTO);
                });

        // Lay danh sach PoTransactionDTO tu nhieu phieu findPoHeaderIds va ignore poTransactionIds
        poTransactionRepo.getPoTransactionBy(cid, findPoHeaderIds, poTransactionIds, ENTITY_ACTIVE)
                .forEach(transaction -> {
                    Optional.ofNullable(transaction.getId()).ifPresent(poTransactionIds::add);
                    GrTransactionDTO grTransactionDTO = GrTransaction.create(context, transaction);
                    processDTOs.add(grTransactionDTO);

                    poTransactionByMap.put(transaction.getId(), transaction);

                    ItemBaseDTO itemBaseDTO = ItemBaseDTO.builder()
                            .itemId(transaction.getItemId())
                            .unit(transaction.getUnit())
                            .quantity(transaction.getQuantity())
                            .build();
                    itemBaseDTOByMap.put(transaction.getCode(), itemBaseDTO);
                });

        // Lay du lieu PoHeader theo poHeaderIds
        Map<Long, PoHeader> poHeaderByMap = poHeaderRepo.findByCompanyIdAndIdIn(cid, poHeaderIds)
                .collect(Collectors.toMap(PoHeader::getId, header -> header));

        // Lay du lieu GrnTransaction theo PoTransactionId de tinh so luong da nhan
        *//*Map<Long, Double> currentQuantityReceivedByMap = grTransactionRepo.sumQuantityReceivedByPoTransactionIds(cid, poTransactionIds)
                .stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Double) row[1]
                ));*//*

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau

        Map<String, Double> updatePOByMap = new HashMap<>();

        processDTOs.forEach(dto -> {
            Long id = dto.getId();
            Long itemId = dto.getItemId();

            String oldUnit = null;
            Long oldItemId = null;
            double oldQuantity = 0D;

            // Kiem tra PoHeader co ton tai khong
            PoHeader poHeader = poHeaderByMap.get(dto.getPoHeaderId());
            if (ObjectUtils.isEmpty(poHeader)) {
                handleInfoMessages(
                        showError, infoMessages, id, "poHeader",
                        ValidationCode.po_header_not_found
                );
            }

            // Kiem tra PoTransaction co ton tai khong
            PoTransaction poTransaction = poTransactionByMap.getOrDefault(dto.getPoTransactionId(), new PoTransaction());
            if (ObjectUtils.isEmpty(poTransaction.getId())) {
                handleInfoMessages(
                        showError, infoMessages, id, "poTransaction",
                        ValidationCode.po_transaction_not_found
                );
            }

            ItemDTO itemDTO = itemDTOByMap.getOrDefault(itemId, new ItemDTO());
            if (ObjectUtils.isEmpty(itemDTO.getId())) {
                handleInfoMessages(
                        showError, infoMessages, id, "item",
                        ValidationCode.gr_transaction_not_found_item_id
                );
            }

            String key = StringUtils.buildMultiKey(dto.getPoHeaderId(), dto.getPoTransactionId());
            GrTransaction transaction = existTransactionCodeByMap.get(key);
            if (ObjectUtils.isEmpty(transaction)) {
                dto.setPoHeaderId(poHeader.getId());
                dto.setPoHeaderCode(poHeader.getCode());
                dto.setPoTransactionId(poTransaction.getId());
                dto.setPoTransactionCode(poTransaction.getCode());
                dto.setCode(generateCode(context, grHeader));
                transaction = GrTransaction.create(context, grHeader, dto, poTransaction);
            } else {
                oldUnit = transaction.getUnit();
                oldItemId = transaction.getItemId();
                oldQuantity = transaction.getQuantity();
                transaction.update(context, dto);
            }

            // Validate du lieu lai xem da dung chua
            validateConfirm(showError, infoMessages, id, dto);

            // Hang hoa trong lenh nhap
            String poUnit = poTransaction.getUnit();
            double poQuantity = poTransaction.getQuantity();
            ItemDTO poItemDTO = itemDTOByMap.getOrDefault(poTransaction.getItemId(), new ItemDTO());
            Map<String, Double> poItemExchangeByMap = UnitConverter.convertAll(poItemDTO, poUnit, poQuantity);
            double basePoQuantity = poItemExchangeByMap.getOrDefault(poItemDTO.getUnit(), 0.0);

            // Hang hoa cu
            double baseOldQuantity = 0.0;
            ItemDTO oldItemDTO = itemDTOByMap.get(oldItemId);
            if (oldQuantity > 0 && ObjectUtils.isNotEmpty(oldItemDTO)) {
                Map<String, Double> oldItemExchangeByMap = UnitConverter.convertAll(oldItemDTO, oldUnit, oldQuantity);
                baseOldQuantity = oldItemExchangeByMap.getOrDefault(oldItemDTO.getUnit(), 0.0);
            }

            // Hang hoa moi
            double baseNewQuantity = 0.0;
            if (ObjectUtils.isNotEmpty(itemDTO.getId())) {
                Map<String, Double> newItemExchangeByMap = UnitConverter.convertAll(itemDTO, dto.getUnit(), dto.getQuantity());
                baseNewQuantity = newItemExchangeByMap.getOrDefault(itemDTO.getUnit(), 0.0);
            }

            // Xu ly Update Quantity cho Lenh xuat kho DO
            ValidateUtils.validateAndUpdateQuantity(
                    showError,
                    infoMessages,
                    id,
                    transaction.getPoTransactionCode(),
                    baseNewQuantity,
                    baseOldQuantity,
                    basePoQuantity,
                    updateQuantityPOByMap,
                    updatePOByMap,
                    ValidationCode.po_transaction_check_exceed_received_quantity
            );

            // Cap nhap du lieu giao dich
            existTransactionCodeByMap.put(key, transaction);

            *//* Cap nhat lai so luong da nhan tren PoTransaction
            Double currentQuantityReceived = currentQuantityReceivedByMap.getOrDefault(dto.getPoTransactionId(), 0.0) - oldQuantityReceived;
            Double quantityReceived = Optional.ofNullable(dto.getQuantity()).orElse(0.0) + currentQuantityReceived;
            poTransaction.setGrQuantityReceived(quantityReceived);
            if (poTransaction.getQuantity() - poTransaction.getGrQuantityReceived() < 0) {
                handleInfoMessages(
                        showError, infoMessages, id, "quantity",
                        ValidationCode.po_transaction_check_exceed_received_quantity
                );
            }
            poTransactions.add(poTransaction);*//*
        });

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
            return response;
        }

        List<GrTransaction> processEntities = existTransactionCodeByMap.values().stream().toList();

        // Xu ly tong tien
        processTotalAmount(processEntities, grHeader);

        // Luu du lieu PoTransaction da thuc hien cap nhat so luong nhan
        *//*if (ObjectUtils.isNotEmpty(poTransactions)) {
            poTransactionRepo.saveAll(poTransactions);
        }*//*

        grTransactionRepo.saveAll(processEntities);

        if (ObjectUtils.isNotEmpty(updatePOByMap)) {
            Map<String, Double> convertedMap = UnitConverter.convertToBaseQuantity(updatePOByMap, itemBaseDTOByMap, itemDTOByMap);
            poTransactionService.updateQuantityPo(context, convertedMap);
        }

        return response;
    }*/

    /*@Transactional
    public void updateQuantityInv(RequestContext context, Map<String, Double> updateByMap) {
        if (ObjectUtils.isEmpty(updateByMap)) {
            return;
        }

        Set<String> refCodes = updateByMap.keySet();

        List<GrTransaction> transactions = grTransactionRepo
                .findByCompanyIdAndCodeIn(context.getCompanyId(), refCodes)
                .peek(transaction -> {
                    Double updateQuantity = updateByMap.getOrDefault(transaction.getCode(), 0.0);
                    // transaction.setInvQuantityReceived(updateQuantity);
                    transaction.setModifiedDate(new Date());
                    transaction.setUpdateBy(context.getRequester());
                })
                .collect(Collectors.toList());

        grTransactionRepo.saveAll(transactions);
    }*/

    @Transactional
    public GrTransaction create(RequestContext context, Long grHeaderId, GrTransactionDTO dto) {
        validate(context, null, dto);
        // poTransactionService.updateTransactionReceivedQuantity(context, dto);
        GrHeader grHeader = grHeaderService.findById(context, grHeaderId);
        dto.setCode(generateCode(context, grHeader));
        GrTransaction entity = GrTransaction.create(context, grHeader, dto);
        return grTransactionRepo.save(entity);
    }

    @Transactional
    public GrTransaction update(RequestContext context, Long id, GrTransactionDTO dto) {
        GrTransaction entity = getById(context, id);
        validate(context, entity, dto);
        // poTransactionService.updateTransactionReceivedQuantity(context, dto);
        entity.update(context, dto);
        return grTransactionRepo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        GrTransaction entity = getById(context, id);
        GrHeader poHeader = grHeaderService.findById(context, entity.getHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        // poTransactionService.updateTransactionReceivedQuantity(context, entity);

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

        if (!Objects.equals(refGrHeader.getSiteId(), header.getSiteId())) {
            throw new BusinessException(ValidationCode.gr_header_check_value_ref_site_id);
        }

        boolean checkExists = grTransactionRepo.checkExitsByRefCode(context.getCompanyId(), refCode) > 0;
        if (checkExists) {
            throw new BusinessException(ValidationCode.gr_header_exists_trans_code);
        }

        AtomicReference<BigDecimal> totalAmount = new AtomicReference<>(BigDecimal.ZERO);
        List<GrTransactionDTO> cloneTransactions = new ArrayList<>();

        grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), refCode)
                .forEach(transaction -> {
                    transaction.setRefId(transaction.getId());
                    transaction.setRefCode(transaction.getCode());
                    transaction.setRefHeaderCode(refCode);
                    transaction.setHeaderId(header.getId());
                    transaction.setHeaderCode(header.getCode());
                    transaction.setId(SnowflakeId.getInstance().nextId());
                    transaction.setCode("GR_TRANS_" + transaction.getId());
                    transaction.setNew(true);

                    transaction.updateAudit(context);

                    totalAmount.updateAndGet(t ->
                            t.add(transaction.updateAmount(transaction))
                    );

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
    public GrTransaction getById(RequestContext context, Long id) {
        return grTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getByIds(context.getCompanyId(), ids)) {
            return stream.toList();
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
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeader(RequestContext context, Long headerId) {
        try (Stream<GrTransactionProjection> stream = grTransactionRepo.findByHeaderId(context.getCompanyId(), headerId)) {
            return stream.map(GrTransactionDTO::toDTO).toList();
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
        List<GrTransactionDTO> list = grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), poHeaderCode, -1).toList();
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list, false);

        return list;
    }

    public void processTotalAmount(List<GrTransaction> transactions, GrHeader header) {
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (GrTransaction transaction : transactions) {
            if (ObjectUtils.isNotEmpty(transaction.getTotalAmount())) {
                totalAmount = totalAmount.add(transaction.getTotalAmount());
            }
        }
        header.setTotalAmount(totalAmount);

        grHeaderRepo.save(header);
    }

    private void processBindData(RequestContext context, List<GrTransactionDTO> list, boolean hasRef) {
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

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context.getCompanyId(), context.getRequester(), exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteId(), item.getWarehouseId(), item.getItemId())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOByMap.getOrDefault(dto.getItemId(), new ItemDTO());
            dto.setItemCode(itemDTO.getCode());
            dto.setItemName(itemDTO.getName());
            dto.setItemAccountId(itemDTO.getAccountId());

            String key = StringUtils.buildMultiKey(dto.getSiteId(), dto.getWarehouseId(), dto.getItemId());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);
        });
    }

    private void validateConfirm(
            boolean showError, Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id, GrTransactionDTO dto
    ) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "item",
                    ValidationCode.gr_transaction_not_blank_item_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "site",
                    ValidationCode.gr_transaction_not_blank_site_id
            );
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            handleInfoMessages(
                    showError, infoMessages, id, "warehouse",
                    ValidationCode.gr_transaction_not_blank_warehouse_id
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
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_site_id);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_warehouse_id);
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
    protected List<GrTransactionDTO> listByHeaderIds(Long companyId, Long siteId, Set<Long> headerIds) {
        return grTransactionRepo.getListDataByHeaderIds(companyId, siteId, headerIds).toList();
    }

    @Override
    protected List<GrTransactionDTO> listByTransactionIds(Long companyId, Long siteId, Set<Long> transactionIds) {
        return grTransactionRepo.getListDataByTransactionIds(companyId, siteId, transactionIds).toList();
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

}
