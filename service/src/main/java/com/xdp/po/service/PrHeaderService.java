package com.xdp.po.service;

import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrHeaderRequest;
import com.xdp.po.dto.response.BasePrHeader;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.model.PrHeader;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Slf4j
public class PrHeaderService {
    private final PrHeaderRepo repo;

    @Transactional
    public PrHeader create(RequestContext context, PrHeaderRequest dto) {
        PrHeader entity = PrHeader.of(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public PrHeader update(RequestContext context, Long id, PrHeaderRequest dto) {
        PrHeader entity = findById(context, id);
        entity.updateFrom(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public PrHeader disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public PrHeader enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional
    public PrHeader changeStatus(RequestContext context, Long id, Integer status) {
        PrHeader entity = findById(context, id);
        entity.changeStatus(context, status);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public PrHeader findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));
    }

    @Transactional(readOnly = true)
    public Optional<PrHeader> findByCode(RequestContext context, String code) {
        return repo.findByCompanyIdAndCode(context.getCompanyId(), code);
    }

    @Transactional(readOnly = true)
    public Stream<BasePrHeader> findByIds(RequestContext context, Set<Long> ids) {
        return repo.findByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public Page<PrHeader> search(RequestContext context, BasicSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getType(),
                search.getCode(),
                search.getName(),
                search.getStatus(),
                pageable
        );
    }
}
