package com.xdp.po.service;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.utils.MapUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.cache.PurOrgCacheService;
import com.xdp.po.dto.PurOrgDTO;
import com.xdp.po.dto.projection.PurOrgProjection;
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
@Deprecated(forRemoval = true)
public class PurOrgService {
    @Autowired
    private PurOrgRepo repo;

    @Autowired
    private PurOrgCacheService cacheService;
    @Autowired
    private EntityMappingsService entityMappingsService;

    @Autowired(required = false)
    private com.xdp.po.integration.MdPoCatalog mdPoCatalog;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, PurOrgRequest request) {
        repo.findByCompanyIdAndTypeAndCode(context.getCompanyId(), request.getType(), request.getCode()).ifPresent(purOrg -> {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_org_exists_code);
        });
    }

    private void valid(PurOrgRequest request) {
        if (StringUtils.isEmpty(request.getCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_org_not_blank_code);
        }
        if (StringUtils.isEmpty(request.getName())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_org_not_blank_name);
        }
    }

    @Transactional
    public PurOrg create(RequestContext context, PurOrgRequest request) {
        valid(request);
        checkExists(context, request);
        PurOrg purOrg = repo.save(PurOrg.of(context, request));
        cacheService.putToCache(context.getCompanyId(), BasePurOrg.of(purOrg));
        entityMappingsService.createBatch(context, EntityMapping.of(context, request));
        sendMd(context, purOrg, ApplicationConstants.CMD_CREATE);
        return purOrg;
    }

    @Transactional
    public PurOrg update(RequestContext context, Long id, PurOrgRequest request) throws Exception {
        PurOrg purOrg = findById(context, id);
        valid(request);
        purOrg.update(context, request);
        PurOrg updatedPurOrg = repo.save(purOrg);
        cacheService.putToCache(context.getCompanyId(), BasePurOrg.of(updatedPurOrg));
        entityMappingsService.updateBatch(context, request);
        sendMd(context, purOrg, ApplicationConstants.CMD_UPDATE);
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
        if (mdPoCatalog != null && id != null) {
            com.xdp.md.sdk.dto.scm.PurOrgDTO mdDto = mdPoCatalog.purOrgById(context, id);
            if (mdDto != null) {
                PurOrg org = new PurOrg();
                org.setId(mdDto.getId());
                org.setCompanyId(context.getCompanyId());
                org.setParentId(mdDto.getParentId());
                org.setCode(mdDto.getCode());
                org.setName(mdDto.getName());
                org.setDescription(mdDto.getDescription());
                org.setType(mdDto.getType());
                org.setStatus(mdDto.getStatus());
                return org;
            }
        }
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(ApplicationConstants.ValidationCode.entity_not_found));
    }

    @Transactional(readOnly = true)
    public Page<PurOrg> search(RequestContext context, BasicSearch search, Pageable pageable) {
        return repo.search(context.getCompanyId(), search.getKeyword(), search.getType(), search.getStatus(), pageable);
    }

    @Transactional(readOnly = true)
    public List<PurOrgProjection> getList(RequestContext context, Integer status) {
        return repo.getList(context.getCompanyId(), status).toList();
    }

    @Transactional(readOnly = true)
    public List<PurOrgProjection> getListByUser(RequestContext context) {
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
        if (mdPoCatalog != null) {
            Map<Long, com.xdp.md.sdk.dto.scm.PurOrgDTO> mdMap = mdPoCatalog.purOrgsByIds(context, ids);
            if (mdMap != null && !mdMap.isEmpty()) {
                Map<Long, PurOrgDTO> result = new HashMap<>();
                mdMap.forEach((k, v) -> {
                    if (v != null) {
                        result.put(k, PurOrgDTO.builder()
                                .id(v.getId())
                                .code(v.getCode())
                                .name(v.getName())
                                .description(v.getDescription())
                                .type(v.getType())
                                .status(v.getStatus())
                                .build());
                    }
                });
                if (result.size() == ids.size()) return result;
            }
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
        if (mdPoCatalog != null) {
            Map<Long, com.xdp.md.sdk.dto.scm.PurOrgDTO> mdMap = mdPoCatalog.purOrgsByIds(context, ids);
            if (mdMap != null && !mdMap.isEmpty()) {
                return mdMap.values().stream()
                        .filter(Objects::nonNull)
                        .map(o -> BasePurOrg.builder()
                                .id(o.getId())
                                .code(o.getCode())
                                .name(o.getName())
                                .type(o.getType())
                                .status(o.getStatus())
                                .build())
                        .collect(Collectors.toList());
            }
        }
        try (Stream<BasePurOrg> stream = repo.findByIds(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<String> getCodes(RequestContext context, String type, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        if (mdPoCatalog != null) {
            Map<String, com.xdp.md.sdk.dto.scm.PurOrgDTO> mdMap = mdPoCatalog.purOrgsByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                return new ArrayList<>(mdMap.keySet());
            }
        }
        return repo.getCode(context.getCompanyId(), type, codes);
    }

    @Transactional(readOnly = true)
    public List<PurOrg> getByCodes(RequestContext context, String type, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        if (mdPoCatalog != null) {
            Map<String, com.xdp.md.sdk.dto.scm.PurOrgDTO> mdMap = mdPoCatalog.purOrgsByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                return mdMap.values().stream()
                        .filter(Objects::nonNull)
                        .map(o -> {
                            PurOrg po = new PurOrg();
                            po.setId(o.getId());
                            po.setCompanyId(context.getCompanyId());
                            po.setCode(o.getCode());
                            po.setName(o.getName());
                            po.setType(o.getType());
                            po.setDescription(o.getDescription());
                            po.setStatus(o.getStatus());
                            return po;
                        })
                        .collect(Collectors.toList());
            }
        }
        try (Stream<PurOrg> stream = repo.getPurOrgByCodes(context.getCompanyId(), type, codes)) {
            return stream.toList();
        }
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
                        purOrg.update(requestContext, request);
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
            created.forEach(purOrg -> {
                sendMd(requestContext, purOrg, ApplicationConstants.CMD_CREATE);
            });
        }
        if (!updated.isEmpty()) {
            List<BasePurOrg> basePurOrgs = updated.stream().map(BasePurOrg::of).collect(Collectors.toList());
            cacheService.putMultipleToCache(requestContext.getCompanyId(), basePurOrgs);
            updated.forEach(purOrg -> {
                sendMd(requestContext, purOrg, ApplicationConstants.CMD_UPDATE);
            });
        }

        result.put("created", created.size());
        result.put("updated", updated.size());
        result.put("errors", errors);
        return result;
    }

    /**
     * Nhận PurOrg được md-service broadcast (topic {@code sync-to-app.scm-po-service}, xem
     * {@code PurOrgMdSyncHandler}). Cố ý KHÔNG gọi {@link #create}/{@link #update} vì 2 hàm
     * đó gọi {@link #sendMd} — nếu gọi qua sẽ tạo vòng lặp PO→MD→PO→MD...
     */
    @Transactional
    public void syncFromMd(Long companyId, Map<String, Object> data) {
        String code = MapUtils.getString(data, "code");
        if (StringUtils.isEmpty(code)) {
            log.warn("pur_org syncFromMd skip: missing code, companyId={}, data={}", companyId, data);
            return;
        }

        Object idRaw = data.get("id");
        Long mdId = idRaw == null ? null : Long.valueOf(String.valueOf(idRaw));
        if (mdId == null) {
            log.warn("pur_org syncFromMd skip: missing id, companyId={}, code={}", companyId, code);
            return;
        }

        RequestContext context = RequestContext.of(companyId, "md-service");
        Optional<PurOrg> existing = repo.findByCompanyIdAndId(companyId, mdId);

        if (existing.isEmpty()) {
            Optional<PurOrg> codeConflict = repo.findByCompanyIdAndCode(companyId, code);
            if (codeConflict.isPresent()) {
                log.warn("pur_org syncFromMd skip: ID LECH - md_id={} chua ton tai o PO nhung code={} da co voi po_id={} - can xu ly thu cong",
                        mdId, code, codeConflict.get().getId());
                return;
            }
        }

        boolean isNew = existing.isEmpty();
        PurOrg purOrg = existing.orElseGet(PurOrg::new);
        if (isNew) {
            purOrg.setId(mdId);
            purOrg.setCompanyId(companyId);
            purOrg.setCreateBy(context.getRequester());
            purOrg.setCreateDate(context.getRequestTime());
            purOrg.setStatus(ApplicationConstants.ENTITY_ACTIVE);
        }

        boolean changed = applyMdFields(purOrg, data, isNew);
        if (!changed) {
            log.info("pur_org syncFromMd skip: no change, companyId={}, code={}", companyId, code);
            return;
        }

        purOrg.setUpdateBy(context.getRequester());
        purOrg.setModifiedDate(context.getRequestTime());

        PurOrg saved = repo.save(purOrg);
        cacheService.putToCache(companyId, BasePurOrg.of(saved));

        log.info("pur_org syncFromMd {}: companyId={}, code={}, id={}, status={}",
                isNew ? "CREATE" : "UPDATE", companyId, code, saved.getId(), saved.getStatus());
    }

    private boolean applyMdFields(PurOrg purOrg, Map<String, Object> data, boolean isNew) {
        boolean changed = isNew;

        String name = MapUtils.getString(data, "name");
        String description = MapUtils.getString(data, "description");
        String type = MapUtils.getString(data, "type");
        String code = MapUtils.getString(data, "code");
        Object parentIdRaw = data.get("parentId");
        Long parentId = parentIdRaw == null ? null : Long.valueOf(String.valueOf(parentIdRaw));
        List<Long> orgs = ((List<?>) data.getOrDefault("orgs", List.of())).stream()
                .map(o -> Long.valueOf(String.valueOf(o)))
                .collect(Collectors.toList());
        Object statusRaw = data.get("status");
        Integer status = statusRaw == null ? null : Integer.valueOf(String.valueOf(statusRaw));

        if (!Objects.equals(purOrg.getName(), name)) {
            purOrg.setName(name);
            changed = true;
        }
        if (!Objects.equals(purOrg.getDescription(), description)) {
            purOrg.setDescription(description);
            changed = true;
        }
        if (!Objects.equals(purOrg.getType(), type)) {
            purOrg.setType(type);
            changed = true;
        }
        if (!Objects.equals(purOrg.getCode(), code)) {
            purOrg.setCode(code);
            changed = true;
        }
        if (!Objects.equals(purOrg.getParentId(), parentId)) {
            purOrg.setParentId(parentId);
            changed = true;
        }
        if (!Objects.equals(purOrg.getOrgs(), orgs)) {
            purOrg.setOrgs(orgs);
            changed = true;
        }
        if (status != null && !Objects.equals(purOrg.getStatus(), status)) {
            purOrg.setStatus(status);
            changed = true;
        }
        return changed;
    }

    private void sendMd(RequestContext context, PurOrg purOrg, String action) {
        try {
            EventRequest<Map<String, Object>> eventRequest = new EventRequest<>();
            Map<String, Object> payload = new HashMap<>();
            Map<String, Object> itemInfo = MapUtils.toMap(purOrg);
            payload.put("pur_org", itemInfo);
            payload.put("action", action);
            payload.put("entity", "pur_org");
            payload.put("uid", purOrg.getCreateBy() != null ? purOrg.getCreateBy() : "system");
            eventRequest.setPayload(payload);
            eventRequest.setCompanyId(context.getCompanyId());
            eventRequest.setEvent("sync-entity");
            StaticContextAccessor.getBean(EventPublish.class).publish("md-service", context.getCompanyId(), eventRequest);
            log.info("--------> eventRequest: {}", eventRequest);
        } catch (Exception ignored) {
            log.error("Error sending MD event for sale org: {}", purOrg.getId(), ignored);
        }
    }
}
