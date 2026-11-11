package com.xdp.po.service;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.utils.MapUtils;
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
@Deprecated(forRemoval = true)
public class PurGroupService {

    @Autowired
    private PurGroupRepo repo;

    @Autowired
    private PurGroupCacheService cacheService;

    @Autowired
    private EntityMappingsService entityMappingsService;

    @Autowired
    private InvolveService involveService;

    @Autowired(required = false)
    private com.xdp.po.integration.MdPoCatalog mdPoCatalog;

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
        sendMd(context, updatedPurGroup, ApplicationConstants.CMD_UPDATE);
        return updatedPurGroup;
    }

    @Transactional
    public PurGroup enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public PurGroup findById(RequestContext context, Long id) {
        if (mdPoCatalog != null && id != null) {
            com.xdp.md.sdk.dto.scm.PurGroupDTO mdDto = mdPoCatalog.purGroupById(context, id);
            if (mdDto != null) {
                PurGroup grp = new PurGroup();
                grp.setId(mdDto.getId());
                grp.setCompanyId(context.getCompanyId());
                grp.setParentId(mdDto.getParentId());
                grp.setCode(mdDto.getCode());
                grp.setName(mdDto.getName());
                grp.setDescription(mdDto.getDescription());
                grp.setType(mdDto.getType());
                grp.setStatus(mdDto.getStatus());
                grp.setPurchaseTypes(mdDto.getPurchaseTypes());
                grp.setPermission(mdDto.getPermission());
                return grp;
            }
        }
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
        if (mdPoCatalog != null) {
            Map<Long, com.xdp.md.sdk.dto.scm.PurGroupDTO> mdMap = mdPoCatalog.purGroupsByIds(context, ids);
            if (mdMap != null && !mdMap.isEmpty()) {
                Map<Long, PurGroupDTO> result = new HashMap<>();
                mdMap.forEach((k, v) -> {
                    if (v != null) {
                        result.put(k, PurGroupDTO.builder()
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
        if (mdPoCatalog != null) {
            Map<Long, com.xdp.md.sdk.dto.scm.PurGroupDTO> mdMap = mdPoCatalog.purGroupsByIds(context, ids);
            if (mdMap != null && !mdMap.isEmpty()) {
                return mdMap.values().stream()
                        .filter(Objects::nonNull)
                        .map(g -> BasePurGroup.builder()
                                .id(g.getId())
                                .code(g.getCode())
                                .name(g.getName())
                                .type(g.getType())
                                .status(g.getStatus())
                                .build())
                        .collect(Collectors.toList());
            }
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
        if (mdPoCatalog != null) {
            Map<String, com.xdp.md.sdk.dto.scm.PurGroupDTO> mdMap = mdPoCatalog.purGroupsByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                return new ArrayList<>(mdMap.keySet());
            }
        }
        return repo.getCode(context.getCompanyId(), type, codes);
    }

    @Transactional(readOnly = true)
    public List<PurGroup> getByCodes(RequestContext context, String type, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        if (mdPoCatalog != null) {
            Map<String, com.xdp.md.sdk.dto.scm.PurGroupDTO> mdMap = mdPoCatalog.purGroupsByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                return mdMap.values().stream()
                        .filter(Objects::nonNull)
                        .map(g -> {
                            PurGroup pg = new PurGroup();
                            pg.setId(g.getId());
                            pg.setCompanyId(context.getCompanyId());
                            pg.setCode(g.getCode());
                            pg.setName(g.getName());
                            pg.setType(g.getType());
                            pg.setDescription(g.getDescription());
                            pg.setStatus(g.getStatus());
                            pg.setPurchaseTypes(g.getPurchaseTypes());
                            pg.setPermission(g.getPermission());
                            return pg;
                        })
                        .collect(Collectors.toList());
            }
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

    /**
     * Nhận PurGroup được md-service broadcast (topic {@code sync-to-app.scm-po-service}, xem
     * {@code PurGroupMdSyncHandler}). Cố ý KHÔNG gọi {@link #create}/{@link #update} vì 2 hàm
     * đó gọi {@link #sendMd} — nếu gọi qua sẽ tạo vòng lặp PO→MD→PO→MD... Pattern tách path
     * nhận/gửi này tham khảo từ {@code CategoryService.syncFromMasterData} bên scm-inv-service
     * (đã chạy ổn định trong production).
     *
     * <p>KHÔNG map {@code purchaseTypes} (Hình thức mua hàng) / {@code permission} (Phạm vi dữ
     * liệu) từ payload MD — đây là field chỉ PO quản lý, md-service không có khái niệm này.
     */
    @Transactional
    public void syncFromMd(Long companyId, Map<String, Object> data) {
        String code = MapUtils.getString(data, "code");
        String type = MapUtils.getString(data, "type");
        if (StringUtils.isEmpty(code)) {
            log.warn("pur_group syncFromMd skip: missing code, companyId={}, data={}", companyId, data);
            return;
        }

        Object idRaw = data.get("id");
        Long mdId = idRaw == null ? null : Long.valueOf(String.valueOf(idRaw));
        if (mdId == null) {
            log.warn("pur_group syncFromMd skip: missing id, companyId={}, code={}", companyId, code);
            return;
        }

        RequestContext context = RequestContext.of(companyId, "md-service");
        // Tim theo id (khop voi chieu PO->MD tim theo id o SyncEntityHandler), khong con tim
        // theo type+code nhu truoc - tranh bat doi xung 2 chieu dung 2 khoa khac nhau (nguyen
        // nhan Bug #7).
        Optional<PurGroup> existing = repo.findByCompanyIdAndId(companyId, mdId);

        if (existing.isEmpty()) {
            // Id nay chua co o PO, nhung neu code da ton tai voi 1 id KHAC - nghia la ban ghi
            // dang bi lech ID tu truoc (du lieu cu, xem Bug #7). Khong tao ban ghi trung code,
            // chi canh bao de xu ly thu cong (vd: xoa ban ghi cu roi de MD publish lai).
            Optional<PurGroup> codeConflict = repo.findByCompanyIdAndTypeAndCode(companyId, type, code);
            if (codeConflict.isPresent()) {
                log.warn("pur_group syncFromMd skip: ID LECH - md_id={} chua ton tai o PO nhung "
                                + "code={} da co voi po_id={} - can xu ly thu cong",
                        mdId, code, codeConflict.get().getId());
                return;
            }
        }

        boolean isNew = existing.isEmpty();
        PurGroup purGroup = existing.orElseGet(PurGroup::new);
        if (isNew) {
            purGroup.setId(mdId);
            purGroup.setCompanyId(companyId);
            purGroup.setCreateBy(context.getRequester());
            purGroup.setCreateDate(context.getRequestTime());
            purGroup.setStatus(ApplicationConstants.ENTITY_ACTIVE);
        }

        boolean changed = applyMdFields(purGroup, data, isNew);
        if (!changed) {
            log.info("pur_group syncFromMd skip: no change, companyId={}, type={}, code={}", companyId, type, code);
            return;
        }

        purGroup.setUpdateBy(context.getRequester());
        purGroup.setModifiedDate(context.getRequestTime());

        PurGroup saved = repo.save(purGroup);
        cacheService.putToCache(companyId, BasePurGroup.of(saved));

        log.info("pur_group syncFromMd {}: companyId={}, type={}, code={}, id={}, status={}",
                isNew ? "CREATE" : "UPDATE", companyId, type, code, saved.getId(), saved.getStatus());
    }

    /**
     * Áp field dùng chung từ payload MD vào entity, trả về true nếu có thay đổi thực sự (để
     * tránh ghi DB thừa khi nhận lại chính dữ liệu vừa gửi lên — xem echo round-trip đã biết ở
     * {@code PurGroupService.publishToPo} bên md-service-v3-core). Có đồng bộ {@code status}
     * (active/inactive) vì đây là field dùng chung ở cả 2 bên — chỉ riêng
     * purchaseTypes/permission mới là field PO-only bị loại trừ, theo đúng ràng buộc đã thống
     * nhất.
     */
    @SuppressWarnings("unchecked")
    private boolean applyMdFields(PurGroup purGroup, Map<String, Object> data, boolean isNew) {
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
        Map<String, List<String>> involves = (Map<String, List<String>>) data.getOrDefault("involves", Map.of());
        Object statusRaw = data.get("status");
        Integer status = statusRaw == null ? null : Integer.valueOf(String.valueOf(statusRaw));

        if (!Objects.equals(purGroup.getName(), name)) {
            purGroup.setName(name);
            changed = true;
        }
        if (!Objects.equals(purGroup.getDescription(), description)) {
            purGroup.setDescription(description);
            changed = true;
        }
        if (!Objects.equals(purGroup.getType(), type)) {
            purGroup.setType(type);
            changed = true;
        }
        if (!Objects.equals(purGroup.getCode(), code)) {
            purGroup.setCode(code);
            changed = true;
        }
        if (!Objects.equals(purGroup.getParentId(), parentId)) {
            purGroup.setParentId(parentId);
            changed = true;
        }
        if (!Objects.equals(purGroup.getOrgs(), orgs)) {
            purGroup.setOrgs(orgs);
            changed = true;
        }
        if (!Objects.equals(purGroup.getInvolves(), involves)) {
            purGroup.setInvolves(involves);
            changed = true;
        }
        if (data.containsKey("purchaseTypes") && data.get("purchaseTypes") != null) {
            List<String> purchaseTypes = ((List<?>) data.get("purchaseTypes")).stream()
                    .map(String::valueOf)
                    .collect(Collectors.toList());
            if (!Objects.equals(purGroup.getPurchaseTypes(), purchaseTypes)) {
                purGroup.setPurchaseTypes(purchaseTypes);
                changed = true;
            }
        }
        if (status != null && !Objects.equals(purGroup.getStatus(), status)) {
            purGroup.setStatus(status);
            changed = true;
        }
        return changed;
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
            log.info("pur_group sendMd {}: id={}, code={}, status={}, eventRequest={}",
                    action, purGroup.getId(), purGroup.getCode(), purGroup.getStatus(), eventRequest);
        } catch (Exception ignored) {
            log.error("Error sending MD event for sale org: {}", purGroup.getId(), ignored);
        }
    }

}
