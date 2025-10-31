package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.search.GrTransactionSearch;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.StringUtils;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.InvTransactionDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;
import static com.xdp.po.utils.ValidateUtils.handleInfoMessages;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrTransactionService {

    final GrHeaderRepo grHeaderRepo;
    final GrTransactionRepo grTransactionRepo;
    final PoHeaderRepo poHeaderRepo;
    final PoTransactionRepo poTransactionRepo;

    final SupportService supportService;
    final GrHeaderService grHeaderService;
    final PoHeaderService poHeaderService;
    final PoTransactionService poTransactionService;

    @Transactional(readOnly = true)
    public Page<GrTransactionDTO> search(RequestContext context, GrTransactionSearch search, Pageable pageable) {
        return grTransactionRepo.search(
                context.getCompanyId(),
                search.getGrHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.isRemainingStock(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional
    public InfoResponse processSave(RequestContext context, Long grHeaderId, TransactionRequest<GrTransactionDTO> request) {
        Long cid = context.getCompanyId();

        InfoResponse response = InfoResponse.builder().error(false).build();

        boolean showError = request.isShowError();
        Map<Long, List<InfoMessageDTO>> infoMessages = new HashMap<>();

        GrHeader grHeader = grHeaderService.getById(context, grHeaderId);

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(grHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        Set<Long> deleteIds = request.getDeleteIds();
        List<GrTransactionDTO> DTOs = request.getTransactions();

        if (ObjectUtils.isEmpty(DTOs) && ObjectUtils.isEmpty(deleteIds)) {
            throw new BusinessException(ValidationCode.request_required);
        }

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            poTransactionService.restoreData(context, deleteIds);
            grHeaderService.calculateTotalAmount(context, grHeader, deleteIds);
            grTransactionRepo.deleteByCompanyIdAndIdIn(cid, deleteIds);
        }

        if (ObjectUtils.isEmpty(DTOs)) {
            return response;
        }

        List<GrTransactionDTO> processDTOs = new ArrayList<>();
        List<GrTransaction> processEntities = new ArrayList<>();
        List<PoTransaction> poTransactions = new ArrayList<>();
        Set<Long> findPoHeaderIds = new HashSet<>();
        Set<Long> poHeaderIds = new HashSet<>();
        Set<Long> poTransactionIds = new HashSet<>();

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

        // Lay danh sach PoTransactionDTO tu nhieu phieu findPoHeaderIds va ignore poTransactionIds
        poTransactionRepo.getPoTransactionDTOsBy(cid, findPoHeaderIds, poTransactionIds, ENTITY_ACTIVE)
                .forEach(dto -> {
                    Optional.ofNullable(dto.getId()).ifPresent(poTransactionIds::add);
                    GrTransactionDTO poTransactionDTO = GrTransaction.create(context, dto);
                    processDTOs.add(poTransactionDTO);
                });

        // Lay du lieu cu de cap nhap
        Map<String, GrTransaction> existTransactionByMap = new HashMap<>();
        grTransactionRepo.getGrTransactionBy(cid, grHeaderId, deleteIds)
                .forEach(dto -> {
                    String key = StringUtils.buildMultiKey(dto.getPoHeaderId(), dto.getPoTransactionId());
                    existTransactionByMap.put(key, dto);
                });

        // Lay du lieu PoHeader theo poHeaderIds
        Map<Long, PoHeader> poHeaderByMap = poHeaderRepo.findByCompanyIdAndIdIn(cid, poHeaderIds)
                .collect(Collectors.toMap(PoHeader::getId, header -> header));

        // Lay du lieu PrTransaction theo prTransactionIds
        Map<Long, PoTransaction> poTransactionByMap = poTransactionRepo.findByCompanyIdAndIdIn(cid, poTransactionIds)
                .collect(Collectors.toMap(PoTransaction::getId, transaction -> transaction));

        // Lay du lieu GrnTransaction theo PoTransactionId de tinh so luong da nhan
        Map<Long, Double> currentQuantityReceivedByMap = grTransactionRepo.sumQuantityReceivedByPoTransactionIds(cid, poTransactionIds)
                .stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Double) row[1]
                ));

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau

        processDTOs.forEach(dto -> {
            Long id = dto.getId();

            // Kiem tra PoHeader co ton tai khong
            PoHeader poHeader = poHeaderByMap.get(dto.getPoHeaderId());
            if (ObjectUtils.isEmpty(poHeader)) {
                handleInfoMessages(
                        showError, infoMessages, id, "poHeader",
                        ValidationCode.po_header_not_found
                );
            }

            // Kiem tra PoTransaction co ton tai khong
            PoTransaction poTransaction = poTransactionByMap.get(dto.getPoTransactionId());
            if (ObjectUtils.isEmpty(poTransaction)) {
                handleInfoMessages(
                        showError, infoMessages, id, "poTransaction",
                        ValidationCode.po_transaction_not_found
                );
            }

            Double oldQuantityReceived = 0.0D;

            String key = StringUtils.buildMultiKey(dto.getPoHeaderId(), dto.getPoTransactionId());
            GrTransaction transaction = existTransactionByMap.get(key);
            if (ObjectUtils.isEmpty(transaction)) {
                dto.setPoHeaderId(poHeader.getId());
                dto.setPoHeaderCode(poHeader.getCode());
                dto.setCode(generateCode(context, grHeader));
                transaction = GrTransaction.create(context, grHeader, dto, poTransaction);
            } else {
                oldQuantityReceived = transaction.getQuantity();
                transaction.update(context, dto);
            }
            processEntities.add(transaction);

            // Cap nhap du lieu giao dich
            existTransactionByMap.put(key, transaction);

            // Validate du lieu lai xem da dung chua
            validateConfirm(showError, infoMessages, id, dto);

            // Cap nhat lai so luong da nhan tren PoTransaction
            Double currentQuantityReceived = currentQuantityReceivedByMap.getOrDefault(dto.getPoTransactionId(), 0.0) - oldQuantityReceived;
            Double quantityReceived = Optional.ofNullable(dto.getQuantity()).orElse(0.0) + currentQuantityReceived;
            poTransaction.setQuantityReceived(quantityReceived);
            if (poTransaction.getQuantity() - poTransaction.getQuantityReceived() < 0) {
                handleInfoMessages(
                        showError, infoMessages, id, "quantity",
                        ValidationCode.po_transaction_check_exceed_received_quantity
                );
            }
            poTransactions.add(poTransaction);
        });

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
            return response;
        }

        // Xu ly tong tien
        processTotalAmount(existTransactionByMap.values().stream().toList(), grHeader);

        // Luu du lieu PoTransaction da thuc hien cap nhat so luong nhan
        if (ObjectUtils.isNotEmpty(poTransactions)) {
            poTransactionRepo.saveAll(poTransactions);
        }

        grTransactionRepo.saveAll(processEntities);

        return response;
    }

    @Transactional
    public void updateQuantityInv(RequestContext context, Map<String, Double> updateByMap) {
        if (ObjectUtils.isEmpty(updateByMap)) {
            return;
        }

        Set<String> refCodes = updateByMap.keySet();

        List<GrTransaction> transactions = grTransactionRepo
                .findByCompanyIdAndCodeIn(context.getCompanyId(), refCodes)
                .peek(transaction -> {
                    Double updateQuantity = updateByMap.getOrDefault(transaction.getCode(), 0.0);
                    transaction.setInvQuantityReceived(updateQuantity);
                    transaction.setModifiedDate(new Date());
                    transaction.setUpdateBy(context.getRequester());
                })
                .collect(Collectors.toList());

        grTransactionRepo.saveAll(transactions);
    }

    @Transactional
    public GrTransaction create(RequestContext context, Long grHeaderId, GrTransactionDTO dto) {
        validate(context, null, dto);
        poTransactionService.updateTransactionReceivedQuantity(context, dto);
        GrHeader grHeader = grHeaderService.getById(context, grHeaderId);
        dto.setCode(generateCode(context, grHeader));
        GrTransaction entity = GrTransaction.create(context, grHeader, dto);
        return grTransactionRepo.save(entity);
    }

    @Transactional
    public GrTransaction update(RequestContext context, Long id, GrTransactionDTO dto) {
        GrTransaction entity = getById(context, id);
        validate(context, entity, dto);
        poTransactionService.updateTransactionReceivedQuantity(context, dto);
        entity.update(context, dto);
        return grTransactionRepo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        GrTransaction entity = getById(context, id);
        GrHeader poHeader = grHeaderService.getById(context, entity.getGrHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        poTransactionService.updateTransactionReceivedQuantity(context, entity);

        grTransactionRepo.delete(entity);
    }

    @Transactional(readOnly = true)
    public GrTransaction getById(RequestContext context, Long id) {
        return grTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrTransaction.class, id));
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
    public List<GrTransactionDTO> getByHeaderId(RequestContext context, Long grHeaderId) {
        return grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), grHeaderId, Set.of(-1L), Set.of(-1L), -1).toList();
    }

    @Transactional(readOnly = true)
    public List<GrTransactionDTO> getByHeaderCode(RequestContext context, String poHeaderCode) {
        return grTransactionRepo.getGrTransactionDTOsBy(context.getCompanyId(), poHeaderCode, -1).toList();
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
        if (ObjectUtils.isEmpty(dto.getPoHeaderId())) {
            throw new BusinessException(ValidationCode.gr_transaction_not_blank_po_header_id);
        } else {
            PoHeader header = poHeaderService.getById(context, dto.getPoHeaderId());
            dto.setPoHeaderCode(header.getCode());
        }

        if (ObjectUtils.isNotEmpty(entity)) {
            dto.setId(entity.getId());

            if (ObjectUtils.isEmpty(dto.getGrHeaderId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_blank_gr_header_id);
            } else {
                GrHeader header = grHeaderService.getById(context, dto.getGrHeaderId());
                dto.setGrHeaderCode(header.getCode());
            }

            if (!Objects.equals(entity.getGrHeaderId(), dto.getGrHeaderId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_gr_header_id);
            }
            if (!Objects.equals(entity.getPoHeaderId(), dto.getPoHeaderId())) {
                throw new BusinessException(ValidationCode.gr_transaction_not_change_po_header_id);
            }
            if (!Objects.equals(entity.getPoTransactionId(), dto.getPoTransactionId())) {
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

}
