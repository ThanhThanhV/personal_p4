package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PoTransactionRequest;
import com.xdp.po.dto.search.PoTransactionSearch;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrHeader;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.ValidateUtils;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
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

    final PoTransactionRepo poTransactionRepo;
    final PrHeaderRepo prHeaderRepo;
    final PrTransactionRepo prTransactionRepo;
    final GrTransactionRepo grTransactionRepo;

    final SupportService supportService;
    final PrHeaderService prHeaderService;
    final PoHeaderService poHeaderService;

    @Transactional(readOnly = true)
    public Page<PoTransactionDTO> search(RequestContext context, PoTransactionSearch search, Pageable pageable) {
        return poTransactionRepo.search(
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
            throw new BusinessException(ValidationCode.not_support_state);
        }

        Set<Long> deleteIds = request.getDeleteIds();
        List<PoTransactionDTO> DTOs = request.getTransactions();

        if (ObjectUtils.isEmpty(DTOs) && ObjectUtils.isEmpty(deleteIds)) {
            throw new BusinessException(ValidationCode.request_required);
        }

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            poTransactionRepo.deleteByCompanyIdAndIdIn(context.getCompanyId(), deleteIds);
        }

        if (ObjectUtils.isEmpty(DTOs)) {
            return Collections.emptyList();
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
        Map<Long, PoTransaction> existingByMap = poTransactionRepo.getPoTransactionBy(context.getCompanyId(), poHeaderId, deleteIds)
                .collect(Collectors.toMap(PoTransaction::getId, transaction -> transaction));

        // Lay du lieu PrHeader theo prHeaderIds
        Map<Long, PrHeaderDTO> prHeaderDTOByMap = prHeaderRepo.getByIds(context.getCompanyId(), prHeaderIds)
                .collect(Collectors.toMap(PrHeaderDTO::getId, header -> header));

        // Lay du lieu PrTransaction theo prTransactionIds
        Map<Long, PrTransactionDTO> prTransactionDTOByMap = prTransactionRepo.getByIds(context.getCompanyId(), prTransactionIds)
                .collect(Collectors.toMap(PrTransactionDTO::getId, transaction -> transaction));

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau

        DTOs.forEach(dto -> {
            ValidateUtils.checkExists(prHeaderDTOByMap, dto.getPrHeaderId(), ValidationCode.pr_header_not_found);
            ValidateUtils.checkExists(prTransactionDTOByMap, dto.getPrTransactionId(), ValidationCode.pr_transaction_not_found);

            // Validate du lieu
            validate(dto);

            if (ObjectUtils.isEmpty(dto.getId())) {
                processEntities.add(PoTransaction.create(context, poHeaderId, dto));
            } else {
                PoTransaction existing = existingByMap.get(dto.getId());
                if (ObjectUtils.isEmpty(existing)) {
                    throw new BusinessException(ValidationCode.not_found);
                }
                existing.update(context, dto);
                processEntities.add(existing);
            }
        });

        return poTransactionRepo.saveAll(processEntities);
    }

    @Transactional
    public PoTransaction create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        validate(context, null, dto);
        PoHeader poHeader = poHeaderService.getById(context, poHeaderId);
        dto.setCode(generateCode(context, poHeader));
        PoTransaction entity = PoTransaction.create(context, poHeader.getId(), dto);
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
        PoHeader poHeader = poHeaderService.getById(context, entity.getPoHeaderId());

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
    public List<PoTransactionDTO> getByHeaderId(RequestContext context, Long poHeaderId) {
        return poTransactionRepo.getPoTransactionDTOsBy(context.getCompanyId(), poHeaderId, Set.of(-1L), Set.of(-1L), -1).toList();
    }

    @Transactional(readOnly = true)
    public List<PoTransactionDTO> getByHeaderCode(RequestContext context, String poHeaderCode) {
        return poTransactionRepo.getPoTransactionBy(context.getCompanyId(), poHeaderCode, -1).toList();
    }

    @Transactional
    public void restoreData(RequestContext context, Set<Long> grTransactionIds) {
        Set<Long> poTransactionIds = grTransactionRepo
                .getListDataByTransactionIds(context.getCompanyId(), grTransactionIds)
                .map(GrTransactionDTO::getPoTransactionId)
                .collect(Collectors.toSet());
        if (ObjectUtils.isEmpty(poTransactionIds)) {
            return;
        }

        List<PoTransaction> poTransactions = poTransactionRepo
                .findByCompanyIdAndIdIn(context.getCompanyId(), poTransactionIds)
                .peek(transaction -> {
                    transaction.setQuantityReceived(0.0);
                    transaction.setModifiedDate(new Date());
                    transaction.setUpdateBy(context.getRequester());
                }).collect(Collectors.toList());

        poTransactionRepo.saveAll(poTransactions);
    }

    @Transactional
    public void updateTransactionReceivedQuantity(RequestContext context, GrTransactionDTO dto) {
        updateTransactionReceivedQuantityInternal(
                context,
                dto.getId(),
                dto.getPoTransactionId(),
                dto.getQuantity(),
                true // Cong them (Khi thuc hien them moi hoac cap nhat)
        );
    }

    @Transactional
    public void updateTransactionReceivedQuantity(RequestContext context, GrTransaction grTransaction) {
        updateTransactionReceivedQuantityInternal(
                context,
                grTransaction.getId(),
                grTransaction.getPoTransactionId(),
                grTransaction.getQuantity(),
                false // Khong cong them (Khi thuc hien xoa)
        );
    }

    private void updateTransactionReceivedQuantityInternal(RequestContext context,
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
        entity.setQuantityReceived(totalReceived);

        if (entity.getQuantity() < entity.getQuantityReceived()) {
            throw new BusinessException(ValidationCode.po_transaction_check_exceed_received_quantity);
        }

        poTransactionRepo.save(entity);
    }

    private void validate(RequestContext context, PoTransaction entity, PoTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getPrHeaderId())) {
            throw new BusinessException(ValidationCode.po_transaction_not_blank_pr_header_id);
        } else {
            PrHeader header = prHeaderService.findById(context, dto.getPrHeaderId());
            dto.setPrCode(header.getCode());
        }

        if (ObjectUtils.isNotEmpty(entity)) {
            dto.setId(entity.getId());

            if (ObjectUtils.isEmpty(dto.getPoHeaderId())) {
                throw new BusinessException(ValidationCode.po_transaction_not_blank_po_header_id);
            } else {
                PoHeader header = poHeaderService.getById(context, dto.getPoHeaderId());
                dto.setPoHeaderCode(header.getCode());
            }

            if (!Objects.equals(entity.getPoHeaderId(), dto.getPoHeaderId())) {
                throw new BusinessException(ValidationCode.po_transaction_not_change_po_header_id);
            }
            if (!Objects.equals(entity.getPrHeaderId(), dto.getPrHeaderId())) {
                throw new BusinessException(ValidationCode.po_transaction_not_change_pr_header_id);
            }
            if (!Objects.equals(entity.getPrTransactionId(), dto.getPrTransactionId())) {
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

}
