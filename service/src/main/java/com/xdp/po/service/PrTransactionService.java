package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrTransactionService {

    final PrTransactionRepo repo;

    final SupportService supportService;
    final PrHeaderService prHeaderService;

    @Transactional
    public PrTransaction create(RequestContext context, Long prHeaderId, PrTransactionDTO dto) {
        PrHeader prHeader = prHeaderService.findById(context, prHeaderId);
        dto.setCode(generateCode(context, prHeader));
        validate(dto);
        PrTransaction entity = PrTransaction.create(context, prHeader.getId(), prHeader.getExchangeRate(), dto);
        return repo.save(entity);
    }

    @Transactional
    public List<PrTransaction> createBatch(RequestContext context, Long prHeaderId, List<PrTransactionDTO> DTOs) {
        PrHeader prHeader = prHeaderService.findById(context, prHeaderId);

        if (ObjectUtils.isEmpty(DTOs)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_transaction);
        }

        List<PrTransaction> entities = DTOs.stream()
                .map(dto -> {
                    dto.setCode(generateCode(context, prHeader));
                    return PrTransaction.create(context, prHeader.getId(), prHeader.getExchangeRate(), dto);
                })
                .toList();

        return repo.saveAll(entities);
    }

    @Transactional
    public PrTransaction update(RequestContext context, Long id, PrTransactionDTO dto) {
        PrTransaction entity = findById(context, id);
        PrHeader prHeader = prHeaderService.findById(context, entity.getPrHeaderId());
        validate(dto);
        entity.update(context, dto, prHeader.getExchangeRate());
        return repo.save(entity);
    }

    @Transactional
    public PrTransaction disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public PrTransaction enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional
    public PrTransaction changeStatus(RequestContext context, Long id, Integer status) {
        PrTransaction entity = findById(context, id);
        entity.changeStatus(context, status);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public PrTransaction findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<PrTransaction> findByHeaderId(RequestContext context, Long prHeaderId) {
        return repo.findByCompanyIdAndPrHeaderId(context.getCompanyId(), prHeaderId).toList();
    }

    @Transactional(readOnly = true)
    public List<PrTransaction> findByHeaderIds(RequestContext context, Set<Long> prHeaderIds) {
        return repo.findByPrHeaderIds(context.getCompanyId(), prHeaderIds);
    }

    @Transactional(readOnly = true)
    public Stream<PrTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        return repo.getByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public Page<PrTransactionDTO> search(RequestContext context, Long prHeaderId, Long itemId, Integer status, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                prHeaderId,
                itemId,
                status,
                pageable
        );
    }

    private void validate(PrTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_transaction_not_blank_quantity);
        }
    }

    public String generateCode(RequestContext context, PrHeader header) {
        return supportService.generateCode(
                context,
                ApplicationConstants.EntityType.pr_transaction,
                Map.of(ApplicationConstants.GenCodeType.PR_HEADER.getValue(), header.getCode())
        );
    }

}
