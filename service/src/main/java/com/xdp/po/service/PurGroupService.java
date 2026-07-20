package com.xdp.po.service;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.MapUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.cache.PurGroupCacheService;
import com.xdp.po.dto.PurGroupDTO;
import com.xdp.po.dto.request.PurGroupRequest;
import com.xdp.po.dto.response.BasePurGroup;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.model.EntityMapping;
import com.xdp.po.model.Involve;
import com.xdp.po.model.PurGroup;
import com.xdp.po.repository.PurGroupRepo;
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
public class PurGroupService {

    @Autowired
    private PurGroupRepo repo;

    @Autowired
    private PurGroupCacheService cacheService;

    @Autowired
    private EntityMappingsService entityMappingsService;

    @Autowired
    private InvolveService involveService;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, PurGroupRequest request) {
        repo.findByCompanyIdAndTypeAndCode(context.getCompanyId(), request.getType(), request.getCode()).ifPresent(purGroup -> {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_group_exists_code);
        });
    }

    private void valid(PurGroupRequest request) {
        if (StringUtils.isEmpty(request.getCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_group_not_blank_code);
        }
        if (StringUtils.isEmpty(request.getName())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_group_not_blank_name);
        }
    }

    @Transactional
    public PurGroup create(RequestContext context, PurGroupRequest request) {
        valid(request);
        checkExists(context, request);
        PurGroup purGroup = repo.save(PurGroup.of(context, request));
        cacheService.putToCache(context.getCompanyId(), BasePurGroup.of(purGroup));
        entityMappingsService.createBatch(context, EntityMapping.of(context, request));
        if (ObjectUtils.isNotEmpty(request.getInvolves())) {
            involveService.saveAll(Involve.of(
                    context,
                    PurGroup.class.getSimpleName(),
                    purGroup.getId(),
                    request.getInvolves())
            );
        }
        sendMd(context, purGroup, ApplicationConstants.CMD_CREATE);
        return purGroup;
    }

    @Transactional
    public PurGroup update(RequestContext context, Long id, PurGroupRequest request) throws Exception {
        PurGroup purGroup = findById(context, id);
        valid(request);
        purGroup.updateFrom(context, request);
        PurGroup updatedPurGroup = repo.save(purGroup);
        cacheService.putToCache(context.getCompanyId(), BasePurGroup.of(updatedPurGroup));
        entityMappingsService.updateBatch(context, request);
        involveService.updateInvolves(context, request);
        sendMd(context, purGroup, ApplicationConstants.CMD_UPDATE);
        return updatedPurGroup;
    }

    @Transactional
    public PurGroup disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public PurGroup changeStatus(RequestContext context, Long id, Integer status) {
        PurGroup purGroup = findById(context, id);
        purGroup.changeStatus(context, status);
        PurGroup updatedPurGroup = repo.save(purGroup);
        cacheService.putToCache(context.getCompanyId(), BasePurGroup.of(updatedPurGroup));
        return updatedPurGroup;
    }

    @Transactional
    public PurGroup enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public PurGroup findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(ApplicationConstants.ValidationCode.entity_not_found));
    }

    @Transactional(readOnly = true)
    public Page<PurGroup> search(RequestContext context, BasicSearch search, Pageable pageable) {
        return repo.search(context.getCompanyId(), search.getKeyword(), search.getType(), search.getStatus(), pageable);
    }

    @Transactional(readOnly = true)
    public List<PurGroup> getList(RequestContext context, Integer status) {
        return repo.getList(context.getCompanyId(), status).toList();
    }

    @Transactional(readOnly = true)
    public List<PurGroup> getListByUser(RequestContext context) {
        return repo.getListByUser(context.getCompanyId(), context.getRequester()).toList();
    }

    @Transactional(readOnly = true)
    public List<PurGroup> findByParentId(RequestContext context, Long parentId) {
        return repo.findByCompanyIdAndParentIdAndStatus(context.getCompanyId(), parentId, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public Map<Long, PurGroupDTO> getMapByIds(RequestContext context, Set<Long> ids) {
        if (ObjectUtils.isEmpty(ids)) {
            return Map.of();
        }

        try (Stream<PurGroupDTO> stream = repo.getByIds(context.getCompanyId(), ids)) {
            return stream.collect(Collectors.toMap(
                    PurGroupDTO::getId,
                    Function.identity(),
                    (u1, u2) -> u1
            ));
        }
    }

    @Transactional(readOnly = true)
    public List<BasePurGroup> findByIds(RequestContext context, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        try (Stream<BasePurGroup> stream = repo.findByIds(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<String> getCodes(RequestContext context, String type, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        return repo.getCode(context.getCompanyId(), type, codes);
    }

    @Transactional(readOnly = true)
    public List<PurGroup> getByCodes(RequestContext context, String type, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        try (Stream<PurGroup> stream = repo.getPurGroupByCodes(context.getCompanyId(), type, codes)) {
            return stream.toList();
        }
    }

    @Transactional
    public Map<String, Object> importList(RequestContext requestContext, boolean forceUpdate, String type, List<PurGroupRequest> purGroupRequests) throws Exception {
        Map<String, Object> result = new HashMap<>();
        List<PurGroup> created = new ArrayList<>();
        List<PurGroup> updated = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (PurGroupRequest request : purGroupRequests) {
            try {
                request.setType(type);
                if (forceUpdate) {
                    // Try to find existing by code and type
                    Optional<PurGroup> existing = repo.findByCompanyIdAndTypeAndCode(requestContext.getCompanyId(), type, request.getCode());
                    if (existing.isPresent()) {
                        PurGroup purGroup = existing.get();
                        purGroup.updateFrom(requestContext, request);
                        updated.add(repo.save(purGroup));
                    } else {
                        created.add(repo.save(PurGroup.of(requestContext, request)));
                    }
                } else {
                    created.add(repo.save(PurGroup.of(requestContext, request)));
                }
            } catch (Exception e) {
                log.error("Error importing purGroup: {}", request.getCode(), e);
                errors.add("Error importing " + request.getCode() + ": " + e.getMessage());
            }
        }

        // Update cache
        if (!created.isEmpty()) {
            List<BasePurGroup> basePurGroups = created.stream().map(BasePurGroup::of).collect(Collectors.toList());
            cacheService.putMultipleToCache(requestContext.getCompanyId(), basePurGroups);
            created.forEach(purGroup -> {
                sendMd(requestContext, purGroup, ApplicationConstants.CMD_CREATE);
            });
        }
        if (!updated.isEmpty()) {
            List<BasePurGroup> basePurGroups = updated.stream().map(BasePurGroup::of).collect(Collectors.toList());
            cacheService.putMultipleToCache(requestContext.getCompanyId(), basePurGroups);
            updated.forEach(purGroup -> {
                sendMd(requestContext, purGroup, ApplicationConstants.CMD_UPDATE);
            });
        }

        result.put("created", created.size());
        result.put("updated", updated.size());
        result.put("errors", errors);
        return result;
    }

    private void sendMd(RequestContext context, PurGroup purGroup, String action) {
        try {
            EventRequest<Map<String, Object>> eventRequest = new EventRequest<>();
            Map<String, Object> payload = new HashMap<>();
            Map<String, Object> itemInfo = MapUtils.toMap(purGroup);
            payload.put("pur_group", itemInfo);
            payload.put("action", action);
            payload.put("entity", "pur_group");
            payload.put("uid", purGroup.getCreateBy() != null ? purGroup.getCreateBy() : "system");
            eventRequest.setPayload(payload);
            eventRequest.setCompanyId(context.getCompanyId());
            eventRequest.setEvent("sync-entity");
            StaticContextAccessor.getBean(EventPublish.class).publish("md-service", context.getCompanyId(), eventRequest);
            log.info("--------> eventRequest: {}", eventRequest);
        } catch (Exception ignored) {
            log.error("Error sending MD event for sale org: {}", purGroup.getId(), ignored);
        }
    }

}
