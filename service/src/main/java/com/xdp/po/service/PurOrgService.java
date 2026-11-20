package com.xdp.po.service;

import com.xdp.po.utils.ValidateUtils;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.md.sdk.dto.PurOrgByUserDTO;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.cache.PurOrgCacheService;
import com.xdp.po.integration.PurchasingIdentityResolver;
import com.xdp.po.integration.PurchasingCategoryPublisher;
import com.xdp.scm_po.sdk.dto.PurOrgDTO;
import com.xdp.scm_po.sdk.dto.projection.PurOrgProjection;
import com.xdp.scm_po.sdk.dto.request.PurOrgRequest;
import com.xdp.scm_po.sdk.dto.response.BasePurOrg;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.model.EntityMapping;
import com.xdp.po.model.PurOrg;
import com.xdp.po.repository.PurOrgRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.extern.slf4j.Slf4j;
import io.vertx.core.json.JsonObject;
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

    @Autowired
    private PurchasingIdentityResolver identityResolver;

    @Autowired
    private MdPoCatalog catalog;

    @Autowired
    private PurchasingCategoryPublisher categoryPublisher;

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
        ValidateUtils.validateCode(request.getCode());
        checkExists(context, request);
        PurOrg purOrg = repo.save(PurOrg.of(context, request));
        cacheService.putToCache(context.getCompanyId(), BasePurOrg.of(purOrg));
        entityMappingsService.createBatch(context, EntityMapping.of(context, request));
        sendMd(context, purOrg, ApplicationConstants.CMD_CREATE);
        return purOrg;
    }

    @Transactional
    public PurOrg update(RequestContext context, Long id, PurOrgRequest request) throws Exception {
        PurOrg purOrg = findLocalById(context, id);
        valid(request);
        ValidateUtils.validateCode(request.getCode(), purOrg.getCode());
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
        PurOrg purOrg = findLocalById(context, id);
        purOrg.changeStatus(context, status);
        PurOrg updatedPurOrg = repo.save(purOrg);
        cacheService.putToCache(context.getCompanyId(), BasePurOrg.of(updatedPurOrg));
        sendMd(context, updatedPurOrg, ApplicationConstants.CMD_UPDATE);
        return updatedPurOrg;
    }

    @Transactional
    public PurOrg enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public PurOrg findById(RequestContext context, Long id) {
        return findLocalById(context, id);
    }

    // V1 đọc/ghi bản sao PO để giữ ID và quyền cũ; API V2 dùng MD.
    private PurOrg findLocalById(RequestContext context, Long id) {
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
    public List<PurOrgByUserDTO> getListByUser(RequestContext context) {
        try (Stream<PurOrgProjection> rows = repo.getListByUser(context.getCompanyId(), context.getRequester())) {
            return rows.map(row -> PurOrgByUserDTO.builder()
                    .id(row.getId())
                    .code(row.getCode())
                    .name(row.getName())
                    .type(row.getType())
                    .orgs(row.getOrgs())
                    .purGroupId(row.getPurGroupId())
                    .build()).toList();
        }
    }

    @Transactional(readOnly = true)
    public List<PurOrg> getListByPurGroupId(RequestContext context, Long purGroupId) {
        try (Stream<PurOrg> rows = repo.getListByPurGroupId(
                context.getCompanyId(), context.getRequester(), purGroupId)) {
            return rows.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<PurOrg> findByParentId(RequestContext context, Long parentId) {
        return repo.findByCompanyIdAndParentIdAndStatus(context.getCompanyId(), parentId, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public Map<Long, PurOrgDTO> getMapByIds(RequestContext context, Set<Long> ids) {
        if (ObjectUtils.isEmpty(ids)) return Map.of();
        try (Stream<PurOrgDTO> rows = repo.getByIds(context.getCompanyId(), ids)) {
            return rows.collect(Collectors.toMap(PurOrgDTO::getId, Function.identity(), (first, second) -> first));
        }
    }

    @Transactional(readOnly = true)
    public List<BasePurOrg> findByIds(RequestContext context, Set<Long> ids) {
        if (ObjectUtils.isEmpty(ids)) return List.of();
        try (Stream<BasePurOrg> rows = repo.findByIds(context.getCompanyId(), ids)) {
            return rows.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<String> getCodes(RequestContext context, String type, Set<String> codes) {
        if (ObjectUtils.isEmpty(codes)) return List.of();
        return repo.getCode(context.getCompanyId(), type, codes);
    }

    @Transactional(readOnly = true)
    public List<PurOrg> getByCodes(RequestContext context, String type, Set<String> codes) {
        if (ObjectUtils.isEmpty(codes)) return List.of();
        try (Stream<PurOrg> rows = repo.getPurOrgByCodes(context.getCompanyId(), type, codes)) {
            return rows.toList();
        }
    }

    @Transactional
    public Map<String, Object> importList(RequestContext requestContext, boolean forceUpdate, String type, List<PurOrgRequest> purOrgRequests) throws Exception {
        Map<String, Object> result = new HashMap<>();
        List<PurOrg> created = new ArrayList<>();
        List<PurOrg> updated = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Set<String> codes = purOrgRequests.stream().filter(Objects::nonNull)
                .map(PurOrgRequest::getCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, PurOrg> existingByCode = repo.findByCompanyIdAndCodeIn(requestContext.getCompanyId(), codes)
                .stream().collect(Collectors.toMap(PurOrg::getCode, Function.identity()));
        Set<String> seen = new HashSet<>();
        // Đọc cả tập trước khi xử lý; vòng lặp chỉ validate và dựng dữ liệu, ghi theo lô sau cùng.
        for (PurOrgRequest request : purOrgRequests) {
            try {
                if (request == null) throw new IllegalArgumentException("Import row is required");
                request.setType(type);
                valid(request);
                if (!seen.add(request.getCode())) throw new IllegalArgumentException("Duplicate import code");
                PurOrg existing = existingByCode.get(request.getCode());
                ValidateUtils.validateCode(request.getCode(),
                        forceUpdate && existing != null ? existing.getCode() : null);
                if (existing != null) {
                    if (!forceUpdate) throw new IllegalArgumentException("Code already exists");
                    existing.update(requestContext, request);
                    updated.add(existing);
                } else {
                    created.add(PurOrg.of(requestContext, request));
                }
            } catch (IllegalArgumentException | BusinessException exception) {
                errors.add("Error importing " + (request == null ? "null" : request.getCode()) + ": " + exception.getMessage());
            }
        }
        List<PurOrg> writes = new ArrayList<>(created);
        writes.addAll(updated);
        if (!writes.isEmpty()) repo.saveAll(writes);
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
     * {@code PurchasingMdSyncHandler}). Cố ý KHÔNG gọi {@link #create}/{@link #update} vì 2 hàm
     * đó gọi {@link #sendMd} — nếu gọi qua sẽ tạo vòng lặp PO→MD→PO→MD...
     */
    @Transactional
    public void syncFromMd(Long companyId, Map<String, Object> data) {
        repo.lockPurchasing("po-purchasing:" + companyId);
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
                existing = codeConflict;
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

        Map<String, Object> resolved = new HashMap<>(data);
        Object parent = data.get("parentId");
        if (parent != null)
            resolved.put("parentId", identityResolver.organizationParent(context, Long.valueOf(parent.toString())));
        boolean changed = applyMdFields(purOrg, resolved, isNew);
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
        List<Long> orgs = (data.get("orgs") instanceof List<?> values ? values : List.of()).stream()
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
        categoryPublisher.publishEntity(context, "pur_org", purOrg, action);
    }
}
