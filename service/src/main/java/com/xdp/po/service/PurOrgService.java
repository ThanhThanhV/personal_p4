package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.cache.PurOrgCacheService;
import com.xdp.po.dto.PurGroupDTO;
import com.xdp.po.dto.PurOrgDTO;
import com.xdp.po.dto.projection.PurOrgResponse;
import com.xdp.po.dto.request.PurOrgRequest;
import com.xdp.po.dto.response.BasePurOrg;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.model.EntityMapping;
import com.xdp.po.model.PurOrg;
import com.xdp.po.repository.PurOrgRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Slf4j
public class PurOrgService {
    @Autowired
    private PurOrgRepo repo;

    @Autowired
    private PurOrgCacheService cacheService;
    @Autowired
    private EntityMappingsService entityMappingsService;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, PurOrgRequest request) {
        repo.findByCompanyIdAndTypeAndCode(context.getCompanyId(), request.getType(), request.getCode()).ifPresent(purOrg -> {
            throw new BusinessException(ApplicationConstants.ValidationCode.purorg_type_code_exits);
        });
    }

    private void valid(PurOrgRequest request) {
        /*if (StringUtils.isEmpty(request.getType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.purorg_type_required);
        }*/
        if (StringUtils.isEmpty(request.getCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.purorg_code_required);
        }
    }

    @Transactional
    public PurOrg create(RequestContext context, PurOrgRequest request) {
        valid(request);
        checkExists(context, request);
        PurOrg purOrg = repo.save(PurOrg.of(context, request));
        cacheService.putToCache(context.getCompanyId(), BasePurOrg.of(purOrg));
        entityMappingsService.createBatch(context, EntityMapping.of(context, request));
        return purOrg;
    }

    @Transactional
    public PurOrg update(RequestContext context, Long id, PurOrgRequest request) throws Exception {
        PurOrg purOrg = findById(context, id);
        valid(request);
        purOrg.updateFrom(context, request);
        PurOrg updatedPurOrg = repo.save(purOrg);
        cacheService.putToCache(context.getCompanyId(), BasePurOrg.of(updatedPurOrg));
        entityMappingsService.updateBatch(context, request);
        return updatedPurOrg;
    }

    @Transactional
    public PurOrg disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public PurOrg changeStatus(RequestContext context, Long id, Integer status) {
        PurOrg purOrg = findById(context, id);
        purOrg.changeStatus(context, status);
        PurOrg updatedPurOrg = repo.save(purOrg);
        cacheService.putToCache(context.getCompanyId(), BasePurOrg.of(updatedPurOrg));
        return updatedPurOrg;
    }

    @Transactional
    public PurOrg enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public PurOrg findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(ApplicationConstants.ValidationCode.entity_not_found));
    }

    @Transactional(readOnly = true)
    public Page<PurOrg> search(RequestContext context, BasicSearch search, Pageable pageable) {
        return repo.search(context.getCompanyId(), search.getKeyword(), search.getType(), search.getStatus(), pageable);
    }

    @Transactional(readOnly = true)
    public List<PurOrgResponse> getListByUser(RequestContext context) {
        return repo.getListByUser(context.getCompanyId(), context.getRequester()).toList();
    }

    @Transactional(readOnly = true)
    public List<PurOrg> getListByPurGroupId(RequestContext context, Long purGroupId) {
        return repo.getListByPurGroupId(context.getCompanyId(), context.getRequester(), purGroupId).toList();
    }

    @Transactional(readOnly = true)
    public List<PurOrg> findByParentId(RequestContext context, Long parentId) {
        return repo.findByCompanyIdAndParentIdAndStatus(context.getCompanyId(), parentId, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public Map<Long, PurOrgDTO> getMapByIds(RequestContext context, Set<Long> ids) {
        if (ObjectUtils.isEmpty(ids)) {
            return Map.of();
        }

        try (Stream<PurOrgDTO> stream = repo.getByIds(context.getCompanyId(), ids)) {
            return stream
                    .collect(Collectors.toMap(
                            PurOrgDTO::getId,
                            Function.identity(),
                            (u1, u2) -> u1
                    ));
        }
    }

    @Transactional(readOnly = true)
    public List<BasePurOrg> findByIds(RequestContext context, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return repo.findByIds(context.getCompanyId(), ids).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<String> getCodes(RequestContext context, String type, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        return repo.getCode(context.getCompanyId(), type, codes);
    }

    @Transactional(readOnly = true)
    public List<PurOrg> getByCodes(RequestContext context, String type, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        return repo.getPurOrgByCodes(context.getCompanyId(), type, codes).collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> importList(RequestContext requestContext, boolean forceUpdate, String type, List<PurOrgRequest> purOrgRequests) throws Exception {
        Map<String, Object> result = new HashMap<>();
        List<PurOrg> created = new ArrayList<>();
        List<PurOrg> updated = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (PurOrgRequest request : purOrgRequests) {
            try {
                request.setType(type);
                if (forceUpdate) {
                    // Try to find existing by code and type
                    Optional<PurOrg> existing = repo.findByCompanyIdAndTypeAndCode(requestContext.getCompanyId(), type, request.getCode());
                    if (existing.isPresent()) {
                        PurOrg purOrg = existing.get();
                        purOrg.updateFrom(requestContext, request);
                        updated.add(repo.save(purOrg));
                    } else {
                        created.add(repo.save(PurOrg.of(requestContext, request)));
                    }
                } else {
                    created.add(repo.save(PurOrg.of(requestContext, request)));
                }
            } catch (Exception e) {
                log.error("Error importing purOrg: {}", request.getCode(), e);
                errors.add("Error importing " + request.getCode() + ": " + e.getMessage());
            }
        }

        // Update cache
        if (!created.isEmpty()) {
            List<BasePurOrg> basePurOrgs = created.stream().map(BasePurOrg::of).collect(Collectors.toList());
            cacheService.putMultipleToCache(requestContext.getCompanyId(), basePurOrgs);
        }
        if (!updated.isEmpty()) {
            List<BasePurOrg> basePurOrgs = updated.stream().map(BasePurOrg::of).collect(Collectors.toList());
            cacheService.putMultipleToCache(requestContext.getCompanyId(), basePurOrgs);
        }

        result.put("created", created.size());
        result.put("updated", updated.size());
        result.put("errors", errors);
        return result;
    }
}
