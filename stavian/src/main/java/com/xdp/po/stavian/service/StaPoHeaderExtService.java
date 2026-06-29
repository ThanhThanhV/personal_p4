package com.xdp.po.stavian.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.stavian.dto.request.StaPoHeaderExtRequest;
import com.xdp.po.stavian.model.StaPoHeaderExt;
import com.xdp.po.stavian.repository.StaPoHeaderExtRepo;
import com.xdp.po.stavian.utils.StavianConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
public class StaPoHeaderExtService {

    @Autowired
    private StaPoHeaderExtRepo repo;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, Long poHeaderId) {
        repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId).ifPresent(existing -> {
            throw new BusinessException(StavianConstants.ValidationCode.sta_po_header_ext_already_exists);
        });
    }

    @Transactional
    public StaPoHeaderExt create(RequestContext context, Long poHeaderId, StaPoHeaderExtRequest request) {
        checkExists(context, poHeaderId);
        return repo.save(StaPoHeaderExt.of(context, poHeaderId, request));
    }

    @Transactional
    public StaPoHeaderExt update(RequestContext context, Long id, StaPoHeaderExtRequest request) {
        StaPoHeaderExt entity = findById(context, id);
        entity.updateFrom(context, request);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public StaPoHeaderExt findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(StaPoHeaderExt.class, id));
    }

    @Transactional(readOnly = true)
    public StaPoHeaderExt findByPoHeaderId(RequestContext context, Long poHeaderId) {
        return repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId)
                .orElseThrow(() -> new EntityNotFoundException(StaPoHeaderExt.class, poHeaderId));
    }
}
