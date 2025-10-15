package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.GrnTransactionRequest;
import com.xdp.po.dto.search.GrnTransactionSearch;
import com.xdp.po.model.GrnHeader;
import com.xdp.po.model.GrnTransaction;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.GrnTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrnTransactionService {

    final GrnTransactionRepo repo;
    final PoHeaderRepo poHeaderRepo;
    final PoTransactionRepo poTransactionRepo;

    final SupportService supportService;
    final GrnHeaderService grnHeaderService;
    final PoHeaderService poHeaderService;
    final PoTransactionService poTransactionService;

    @Transactional(readOnly = true)
    public Page<GrnTransactionDTO> search(RequestContext context, GrnTransactionSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getGrnHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional
    public List<GrnTransaction> processSave(RequestContext context, Long grnHeaderId, GrnTransactionRequest request) {
        GrnHeader grnHeader = grnHeaderService.getById(context, grnHeaderId);

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(grnHeader.getStatus(), ApplicationConstants.STATUS_NEW)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }

        Set<Long> deleteIds = request.getDeleteIds();
        List<GrnTransactionDTO> DTOs = request.getTransactions();

        if (ObjectUtils.isEmpty(DTOs)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            repo.deleteByCompanyIdAndIdIn(context.getCompanyId(), deleteIds);
        }

        List<GrnTransaction> processEntities = new ArrayList<>();
        List<PoTransaction> poTransactions = new ArrayList<>();
        Set<Long> poHeaderIds = new HashSet<>();
        Set<Long> poTransactionIds = new HashSet<>();
        var ref = new Object() {
            Set<Long> ignoreIds = new HashSet<>();
        };

        // Lay ra tat ca PoHeaderId, PoTransactionId de validate
        DTOs.forEach(dto -> {
            Optional.ofNullable(dto.getId()).ifPresent(ref.ignoreIds::add);
            Optional.ofNullable(dto.getPoHeaderId()).ifPresent(poHeaderIds::add);
            Optional.ofNullable(dto.getPoTransactionId()).ifPresent(poTransactionIds::add);
        });

        // Lay du lieu cu de cap nhap
        Map<Long, GrnTransaction> existingByMap = repo.getGrnTransactionBy(context.getCompanyId(), grnHeaderId, deleteIds)
                .collect(Collectors.toMap(GrnTransaction::getId, transaction -> transaction));

        // Lay du lieu PoHeader theo poHeaderIds
        Map<Long, PoHeader> poHeaderByMap = poHeaderRepo.findByCompanyIdAndIdIn(context.getCompanyId(), poHeaderIds)
                .collect(Collectors.toMap(PoHeader::getId, header -> header));

        // Lay du lieu PrTransaction theo prTransactionIds
        Map<Long, PoTransaction> poTransactionByMap = poTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), poTransactionIds)
                .collect(Collectors.toMap(PoTransaction::getId, transaction -> transaction));

        // Lay du lieu GrnTransaction theo PoTransactionId de tinh so luong da nhan
        ref.ignoreIds.addAll(existingByMap.keySet());
        if (ObjectUtils.isEmpty(ref.ignoreIds)) {
            ref.ignoreIds = Set.of(-1L);
        }
        Map<Long, Double> currentQuantityReceivedByMap = repo.sumQuantityReceivedByPoTransactionIds(context.getCompanyId(), ref.ignoreIds, poTransactionIds)
                .stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Double) row[1]
                ));

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau

        DTOs.forEach(dto -> {
            // Validate du lieu
            validate(dto);

            // Kiem tra PoHeader co ton tai khong
            PoHeader poHeader = poHeaderByMap.get(dto.getPoHeaderId());
            if (ObjectUtils.isEmpty(poHeader)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.po_header_not_found);
            }

            // Kiem tra PoTransaction co ton tai khong
            PoTransaction poTransaction = poTransactionByMap.get(dto.getPoTransactionId());
            if (ObjectUtils.isEmpty(poTransaction)) {
                throw new BusinessException(ValidationCode.po_transaction_not_found);
            }

            if (ObjectUtils.isEmpty(dto.getId())) {
                dto.setPoHeaderId(poHeader.getId());
                dto.setPoHeaderCode(poHeader.getCode());
                dto.setCode(generateCode(context, grnHeader));
                processEntities.add(GrnTransaction.create(context, grnHeader, dto));
            } else {
                GrnTransaction existing = existingByMap.get(dto.getId());
                if (ObjectUtils.isEmpty(existing)) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.not_found);
                }
                existing.update(context, dto);
                processEntities.add(existing);
            }

            // Cap nhat lai so luong da nhan tren PoTransaction
            Double currentQuantityReceived = currentQuantityReceivedByMap.getOrDefault(dto.getPoTransactionId(), 0.0);
            Double quantityReceived = Optional.ofNullable(dto.getQuantity()).orElse(0.0) + currentQuantityReceived;
            poTransaction.setQuantityReceived(quantityReceived);
            if (poTransaction.getQuantity() - poTransaction.getQuantityReceived() < 0) {
                throw new BusinessException(ValidationCode.po_transaction_check_exceed_received_quantity);
            }
            poTransactions.add(poTransaction);
        });

        // Luu du lieu PoTransaction da thuc hien cap nhat so luong nhan
        if (ObjectUtils.isNotEmpty(poTransactions)) {
            poTransactionRepo.saveAll(poTransactions);
        }

        return repo.saveAll(processEntities);
    }

    @Transactional
    public GrnTransaction create(RequestContext context, Long grnHeaderId, GrnTransactionDTO dto) {
        validate(context, null, dto);
        poTransactionService.updateTransactionReceivedQuantity(context, dto);
        GrnHeader grnHeader = grnHeaderService.getById(context, grnHeaderId);
        dto.setCode(generateCode(context, grnHeader));
        GrnTransaction entity = GrnTransaction.create(context, grnHeader, dto);
        return repo.save(entity);
    }

    @Transactional
    public GrnTransaction update(RequestContext context, Long id, GrnTransactionDTO dto) {
        GrnTransaction entity = getById(context, id);
        validate(context, entity, dto);
        poTransactionService.updateTransactionReceivedQuantity(context, dto);
        entity.update(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        GrnTransaction entity = getById(context, id);
        GrnHeader poHeader = grnHeaderService.getById(context, entity.getGrnHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        poTransactionService.updateTransactionReceivedQuantity(context, entity);

        repo.delete(entity);
    }

    @Transactional(readOnly = true)
    public GrnTransaction getById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrnTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public GrnTransactionDTO getByCode(RequestContext context, String code) {
        return repo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(GrnTransaction.class, code));
    }

    @Transactional(readOnly = true)
    public List<GrnTransactionDTO> getByCodes(RequestContext context, Set<String> codes) {
        try (Stream<GrnTransactionDTO> stream = repo.getByCodes(context.getCompanyId(), codes)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<GrnTransactionDTO> getByGrnHeaderId(RequestContext context, Long grnHeaderId) {
        return repo.getGrnTransactionBy(context.getCompanyId(), grnHeaderId, Set.of(-1L), Set.of(-1L), -1).toList();
    }

    @Transactional(readOnly = true)
    public List<GrnTransactionDTO> getByGrnHeaderCode(RequestContext context, String poHeaderCode) {
        return repo.getGrnTransactionBy(context.getCompanyId(), poHeaderCode, -1).toList();
    }

    private void validate(RequestContext context, GrnTransaction entity, GrnTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getPoHeaderId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.grn_transaction_not_blank_po_header_id);
        } else {
            PoHeader header = poHeaderService.getById(context, dto.getPoHeaderId());
            dto.setPoHeaderCode(header.getCode());
        }

        if (ObjectUtils.isNotEmpty(entity)) {
            dto.setId(entity.getId());

            if (ObjectUtils.isEmpty(dto.getGrnHeaderId())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.grn_transaction_not_blank_grn_header_id);
            } else {
                GrnHeader header = grnHeaderService.getById(context, dto.getGrnHeaderId());
                dto.setGrnHeaderCode(header.getCode());
            }

            if (!Objects.equals(entity.getGrnHeaderId(), dto.getGrnHeaderId())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.grn_transaction_not_change_grn_header_id);
            }
            if (!Objects.equals(entity.getPoHeaderId(), dto.getPoHeaderId())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.grn_transaction_not_change_po_header_id);
            }
            if (!Objects.equals(entity.getPoTransactionId(), dto.getPoTransactionId())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.grn_transaction_not_change_po_transaction_id);
            }
        }

        validateBase(dto);
    }

    private void validate(GrnTransactionDTO dto) {
        validateBase(dto);
    }

    private void validateBase(GrnTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_site_id);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_warehouse_id);
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_unit);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_quantity);
        }
    }

    public String generateCode(RequestContext context, GrnHeader header) {
        return supportService.generateCode(
                context,
                EntityType.grn_transaction,
                Map.of(GenCodeType.GRN_HEADER.getValue(), header.getCode())
        );
    }

}
