package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PoTransactionRequest;
import com.xdp.po.dto.response.BasePrHeader;
import com.xdp.po.dto.response.BasePrTransaction;
import com.xdp.po.dto.search.PoTransactionSearch;
import com.xdp.po.model.GrnTransaction;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.GrnTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ValidateUtils;
import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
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

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PoTransactionService {

    final PoTransactionRepo repo;
    final PrHeaderRepo prHeaderRepo;
    final PrTransactionRepo prTransactionRepo;
    final GrnTransactionRepo grnTransactionRepo;

    final PoHeaderService poHeaderService;

    @Transactional(readOnly = true)
    public Page<PoTransactionDTO> search(RequestContext context, PoTransactionSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getPoHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.isRemainingStock(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional
    public List<PoTransaction> processSave(RequestContext context, Long poHeaderId, PoTransactionRequest request) {
        PoHeader poHeader = poHeaderService.getById(context, poHeaderId);

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), ApplicationConstants.STATUS_NEW)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }

        Set<Long> deleteIds = request.getDeleteIds();
        List<PoTransactionDTO> DTOs = request.getTransactions();

        if (ObjectUtils.isEmpty(DTOs)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            repo.deleteByCompanyIdAndIdIn(context.getCompanyId(), deleteIds);
        }

        List<PoTransaction> processEntities = new ArrayList<>();
        Set<Long> prHeaderIds = new HashSet<>();
        Set<Long> prTransactionIds = new HashSet<>();

        // Lay ra tat ca PrHeaderId, PrTransactionId de validate
        DTOs.forEach(dto -> {
            Optional.ofNullable(dto.getPrHeaderId()).ifPresent(prHeaderIds::add);
            Optional.ofNullable(dto.getPrTransactionId()).ifPresent(prTransactionIds::add);
        });

        // Lay du lieu cu de cap nhap
        Map<Long, PoTransaction> existingByMap = repo.getPoTransactionBy(context.getCompanyId(), poHeaderId, deleteIds)
                .collect(Collectors.toMap(PoTransaction::getId, poTransaction -> poTransaction));

        // Lay du lieu PrHeader theo prHeaderIds
        Map<Long, BasePrHeader> prHeaderByMap = prHeaderRepo.findByIds(context.getCompanyId(), prHeaderIds)
                .collect(Collectors.toMap(BasePrHeader::getId, prHeader -> prHeader));

        // Lay du lieu PrTransaction theo prTransactionIds
        Map<Long, BasePrTransaction> prTransactionByMap = prTransactionRepo.findByIds(context.getCompanyId(), prTransactionIds)
                .collect(Collectors.toMap(BasePrTransaction::getId, prTransaction -> prTransaction));

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau

        DTOs.forEach(dto -> {
            ValidateUtils.checkExists(prHeaderByMap, dto.getPrHeaderId(), ApplicationConstants.ValidationCode.pr_header_not_found);
            ValidateUtils.checkExists(prTransactionByMap, dto.getPrTransactionId(), ApplicationConstants.ValidationCode.pr_transaction_not_found);

            // Validate du lieu
            validate(dto);

            if (ObjectUtils.isEmpty(dto.getId())) {
                processEntities.add(PoTransaction.create(context, poHeaderId, dto));
            } else {
                PoTransaction existing = existingByMap.get(dto.getId());
                if (ObjectUtils.isEmpty(existing)) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.not_found);
                }
                existing.update(context, dto);
                processEntities.add(existing);
            }
        });

        return repo.saveAll(processEntities);
    }

    @Transactional
    public PoTransaction create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        validate(dto);
        PoHeader poHeader = poHeaderService.getById(context, poHeaderId);
        PoTransaction entity = PoTransaction.create(context, poHeader.getId(), dto);
        return repo.save(entity);
    }

    @Transactional
    public PoTransaction update(RequestContext context, Long id, PoTransactionDTO dto) {
        validate(dto);
        PoTransaction entity = getById(context, id);
        poHeaderService.getById(context, dto.getPrHeaderId());
        entity.update(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        PoTransaction entity = getById(context, id);
        PoHeader poHeader = poHeaderService.getById(context, entity.getPoHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), ApplicationConstants.STATUS_NEW)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }

        repo.delete(entity);
    }

    @Transactional(readOnly = true)
    public PoTransaction getById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByPoHeaderId(RequestContext context, Long poHeaderId) {
        return repo.getPoTransactionBy(context.getCompanyId(), poHeaderId, Set.of(-1L), Set.of(-1L), -1).toList();
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByPoHeaderCode(RequestContext context, String poHeaderCode) {
        return repo.getPoTransactionBy(context.getCompanyId(), poHeaderCode, -1).toList();
    }

    @Transactional
    public void updateTransactionReceivedQuantity(RequestContext context, GrnTransactionDTO dto) {
        updateTransactionReceivedQuantityInternal(
                context,
                dto.getId(),
                dto.getPoTransactionId(),
                dto.getQuantity(),
                true // Cong them (Khi thuc hien them moi hoac cap nhat)
        );
    }

    @Transactional
    public void updateTransactionReceivedQuantity(RequestContext context, GrnTransaction grnTransaction) {
        updateTransactionReceivedQuantityInternal(
                context,
                grnTransaction.getId(),
                grnTransaction.getPoTransactionId(),
                grnTransaction.getQuantity(),
                false // Khong cong them (Khi thuc hien xoa)
        );
    }

    private void updateTransactionReceivedQuantityInternal(RequestContext context,
                                                           Long id,
                                                           Long poTransactionId,
                                                           Double quantity,
                                                           boolean includeCurrent) {
        Long ignoreId = Optional.ofNullable(id).orElse(-1L);

        Double currentQuantity = grnTransactionRepo.sumQuantityReceivedByPoTransactionId(
                context.getCompanyId(), ignoreId, poTransactionId
        );
        double totalReceived = (currentQuantity == null ? 0D : currentQuantity);
        if (includeCurrent) {
            totalReceived += (quantity == null ? 0D : quantity);
        }

        PoTransaction entity = repo.findByCompanyIdAndId(context.getCompanyId(), poTransactionId)
                .orElseThrow(() -> new EntityNotFoundException(PoTransaction.class, poTransactionId));
        entity.setQuantityReceived(totalReceived);

        if (entity.getQuantity() < entity.getQuantityReceived()) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_check_exceed_received_quantity);
        }

        repo.save(entity);
    }

    private void validate(PoTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_not_blank_site_id);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_not_blank_warehouse_id);
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_not_blank_unit);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_transaction_not_blank_quantity);
        }
    }

}
