package com.xdp.po.service;

import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrItemRequest;
import com.xdp.po.dto.response.BasePrItem;
import com.xdp.po.mapper.PrItemMapper;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrItem;
import com.xdp.po.repository.PrItemRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class PrItemService {
    private final PrItemRepo repo;
    private final PrHeaderService prHeaderService;

    @Transactional
    public PrItem create(RequestContext context, Long prId, PrItemRequest dto) {
        PrHeader prHeader = prHeaderService.findById(context, prId);
        PrItem entity = PrItemMapper.create(context, prHeader.getId(), prHeader.getExchangeRate(), dto);
        return repo.save(entity);
    }

    @Transactional
    public List<PrItem> createBatch(RequestContext context, Long prId, List<PrItemRequest> dtos) {
        PrHeader prHeader = prHeaderService.findById(context, prId);
        List<PrItem> entities = dtos.stream()
                .map(dto -> PrItemMapper.create(context, prHeader.getId(), prHeader.getExchangeRate(), dto))
                .toList();
        return repo.saveAll(entities);
    }

    @Transactional
    public PrItem update(RequestContext context, Long id, PrItemRequest dto) {
        PrItem entity = findById(context, id);
        PrHeader prHeader = prHeaderService.findById(context, entity.getPrId());
        PrItemMapper.update(context, entity, dto, prHeader.getExchangeRate());
        return repo.save(entity);
    }

    @Transactional
    public PrItem disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public PrItem enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional
    public PrItem changeStatus(RequestContext context, Long id, Integer status) {
        PrItem entity = findById(context, id);
        PrItemMapper.changeStatus(context, entity, status);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public PrItem findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrItem.class, id));
    }

    @Transactional(readOnly = true)
    public List<PrItem> findByPrId(RequestContext context, Long prId) {
        return repo.findByCompanyIdAndPrId(context.getCompanyId(), prId).toList();
    }

    @Transactional(readOnly = true)
    public List<PrItem> findByPrIds(RequestContext context, Set<Long> prIds) {
        return repo.findByPrIds(context.getCompanyId(), prIds);
    }

    @Transactional(readOnly = true)
    public Stream<BasePrItem> findByIds(RequestContext context, Set<Long> ids) {
        return repo.findByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public Page<PrItem> search(RequestContext context, Long prId, Long itemId, Integer status, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                prId,
                itemId,
                status,
                pageable
        );
    }
}
