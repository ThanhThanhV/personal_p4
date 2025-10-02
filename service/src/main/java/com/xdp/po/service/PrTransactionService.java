package com.xdp.po.service;

import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrTransactionRequest;
import com.xdp.po.dto.response.BasePrTransaction;
import com.xdp.po.mapper.PrTransactionMapper;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class PrTransactionService {
    private final PrTransactionRepo repo;
    private final PrHeaderService prHeaderService;

    @Transactional
    public PrTransaction create(RequestContext context, Long prId, PrTransactionRequest dto) {
        PrHeader prHeader = prHeaderService.findById(context, prId);
        PrTransaction entity = PrTransactionMapper.create(context, prHeader.getId(), prHeader.getExchangeRate(), dto);
        return repo.save(entity);
    }

    @Transactional
    public List<PrTransaction> createBatch(RequestContext context, Long prId, List<PrTransactionRequest> dtos) {
        PrHeader prHeader = prHeaderService.findById(context, prId);
        List<PrTransaction> entities = dtos.stream()
                .map(dto -> PrTransactionMapper.create(context, prHeader.getId(), prHeader.getExchangeRate(), dto))
                .toList();
        return repo.saveAll(entities);
    }

    @Transactional
    public PrTransaction update(RequestContext context, Long id, PrTransactionRequest dto) {
        PrTransaction entity = findById(context, id);
        PrHeader prHeader = prHeaderService.findById(context, entity.getPrHeaderId());
        PrTransactionMapper.update(context, entity, dto, prHeader.getExchangeRate());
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
        PrTransactionMapper.changeStatus(context, entity, status);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public PrTransaction findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<PrTransaction> findByPrHeaderId(RequestContext context, Long prHeaderId) {
        return repo.findByCompanyIdAndPrHeaderId(context.getCompanyId(), prHeaderId).toList();
    }

    @Transactional(readOnly = true)
    public List<PrTransaction> findByPrIds(RequestContext context, Set<Long> prIds) {
        return repo.findByPrIds(context.getCompanyId(), prIds);
    }

    @Transactional(readOnly = true)
    public Stream<BasePrTransaction> findByIds(RequestContext context, Set<Long> ids) {
        return repo.findByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public Page<PrTransaction> search(RequestContext context, Long prId, Long itemId, Integer status, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                prId,
                itemId,
                status,
                pageable
        );
    }

}
