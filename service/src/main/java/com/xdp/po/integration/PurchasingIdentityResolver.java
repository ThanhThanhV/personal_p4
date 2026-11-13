package com.xdp.po.integration;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.PurGroupDTO;
import com.xdp.md.sdk.dto.PurOrgDTO;
import com.xdp.po.model.PurGroup;
import com.xdp.po.model.PurOrg;
import com.xdp.po.repository.PurGroupRepo;
import com.xdp.po.repository.PurOrgRepo;
import com.xdp.scm_po.sdk.dto.response.BasePurGroup;
import com.xdp.scm_po.sdk.dto.response.BasePurOrg;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
@Slf4j
public class PurchasingIdentityResolver {

    private final MdPoCatalog catalog;

    private final PurOrgRepo orgs;

    private final PurGroupRepo groups;

    /**
     * Phạm vi quyền lấy từ MD cho một request; tập rỗng dùng ID âm để SQL IN không mở rộng quyền.
     */
    public record Access(Set<Long> groupIds, Set<Long> readGroupIds, Set<Long> readOrgIds,
                         Set<Long> decentralizedOrgIds, Set<Long> ownDecentralizedOrgIds, Set<Long> centralizedOrgIds,
                         Set<Long> selectedOrgIds, boolean selectedOrganizationActive) {

    }

    @Transactional(readOnly = true)
    public Access access(RequestContext context) {
        return access(context, -1L, -1L, true);
    }

    @Transactional(readOnly = true)
    public Access access(RequestContext context, Long groupId, Long orgId) {
        return access(context, groupId, orgId, true);
    }

    @Transactional(readOnly = true)
    public Access groupAccess(RequestContext context) {
        return access(context, -1L, -1L, false);
    }

    private Access access(RequestContext context, Long groupId, Long orgId, boolean includeOrganizations) {
        // Không chấp nhận ký hiệu lấy toàn bộ user trên đường phân quyền nghiệp vụ.
        if (context.getRequester() == null || context.getRequester().isBlank() || "#".equals(context.getRequester())) {
            throw new IllegalArgumentException("A concrete requester is required for purchasing permissions");
        }
        List<PurGroupDTO> authorized = catalog.purGroupsByUser(context).stream()
                .filter(group -> context.getCompanyId().equals(group.getCompanyId()))
                .filter(group -> Integer.valueOf(1).equals(group.getStatus()))
                .toList();
        Map<Long, PurGroupDTO> selectedGroups = groupId == null || groupId == -1L ? Map.of()
                : groupsForDocuments(context, Set.of(groupId));
        Long selectedGroupId = groupId != null && selectedGroups.containsKey(groupId)
                ? selectedGroups.get(groupId).getId() : groupId;
        Set<Long> orgIds = authorized.stream().filter(group -> group.getOrgs() != null)
                .flatMap(group -> group.getOrgs().stream()).collect(Collectors.toSet());
        Map<Long, PurOrgDTO> selectedOrgs = orgId == null || orgId == -1L ? Map.of()
                : organizationsForDocuments(context, Set.of(orgId));
        Long selectedOrgId = orgId != null && selectedOrgs.containsKey(orgId)
                ? selectedOrgs.get(orgId).getId() : orgId;
        if (selectedOrgId != null && selectedOrgId != -1L) orgIds.add(selectedOrgId);
        Map<Long, PurOrgDTO> organizations = includeOrganizations ? catalog.purOrgsByIds(context, orgIds) : Map.of();
        Set<String> codes = authorized.stream().map(PurGroupDTO::getCode).collect(Collectors.toSet());
        List<PurGroup> aliases = codes.isEmpty() ? List.of()
                : groups.findByCompanyIdAndCodeIn(context.getCompanyId(), codes);
        Map<String, Set<Long>> idsByCode = new HashMap<>();
        for (PurGroup alias : aliases) {
            idsByCode.computeIfAbsent(alias.getCode(), key -> new HashSet<>()).add(alias.getId());
        }
        Set<Long> membershipIds = new HashSet<>();
        Set<Long> readableGroups = new HashSet<>();
        Set<Long> readableOrgs = new HashSet<>();
        Set<Long> decentralized = new HashSet<>();
        Set<Long> centralized = new HashSet<>();
        Set<Long> ownDecentralized = new HashSet<>();
        for (PurGroupDTO group : authorized) {
            Set<Long> documentIds = new HashSet<>(idsByCode.getOrDefault(group.getCode(), Set.of()));
            documentIds.add(group.getId());
            membershipIds.addAll(documentIds);
            boolean admin = hasRole(group, "admin", context.getRequester());
            boolean canReadGroup = admin || (hasRole(group, "member", context.getRequester())
                    && "READ_GROUP".equals(group.getPermission()));
            if (canReadGroup) readableGroups.addAll(documentIds);
            Set<Long> covered = coveredOrganizations(context, group.getOrgs(), organizations, -1L);
            if (canReadGroup) readableOrgs.addAll(covered);
            if (groupId != null && groupId != -1L && !group.getId().equals(selectedGroupId)) continue;
            Set<Long> filtered = coveredOrganizations(context, group.getOrgs(), organizations, selectedOrgId);
            if (group.getPurchaseTypes() != null && group.getPurchaseTypes().contains("decentralized") && canReadGroup) {
                decentralized.addAll(filtered);
            }
            if (group.getPurchaseTypes() != null && group.getPurchaseTypes().contains("decentralized")
                    && hasRole(group, "member", context.getRequester()) && "READ_ONLY".equals(group.getPermission())) {
                ownDecentralized.addAll(filtered);
            }
            if (group.getPurchaseTypes() != null && group.getPurchaseTypes().contains("centralized")) {
                centralized.addAll(filtered);
            }
        }
        // Quyền tự xem chứng từ vẫn giữ như PO cũ; org được chọn phải tồn tại và active ở MD.
        boolean allOrganizations = selectedOrgId == null || selectedOrgId == -1L;
        // Không chọn tổ chức: dùng phạm vi MD đã cấp, không chặn toàn bộ API tham chiếu.
        Set<Long> selected = allOrganizations ? readableOrgs
                : coveredOrganizations(context, List.of(selectedOrgId), organizations, selectedOrgId);
        return new Access(sqlIds(membershipIds), sqlIds(readableGroups), sqlIds(readableOrgs),
                sqlIds(decentralized), sqlIds(ownDecentralized), sqlIds(centralized), sqlIds(selected),
                allOrganizations || selectedOrgId != null && organizations.containsKey(selectedOrgId)
                        && context.getCompanyId().equals(organizations.get(selectedOrgId).getCompanyId())
                        && Integer.valueOf(1).equals(organizations.get(selectedOrgId).getStatus()));
    }

    private static boolean hasRole(PurGroupDTO group, String role, String requester) {
        return group.getInvolves() != null && group.getInvolves().get(role) != null
                && group.getInvolves().get(role).contains(requester);
    }

    private static Set<Long> coveredOrganizations(RequestContext context, List<Long> ids,
                                                  Map<Long, PurOrgDTO> organizations, Long selectedId) {
        Set<Long> result = new HashSet<>();
        if (ids == null) return result;
        for (Long id : ids) {
            if (selectedId != null && selectedId != -1L && !selectedId.equals(id)) continue;
            PurOrgDTO org = organizations.get(id);
            if (org != null && context.getCompanyId().equals(org.getCompanyId())
                    && Integer.valueOf(1).equals(org.getStatus()) && org.getOrgs() != null) {
                result.addAll(org.getOrgs());
            }
        }
        return result;
    }

    private static Set<Long> sqlIds(Set<Long> values) {
        return values.isEmpty() ? Set.of(-2L) : Set.copyOf(values);
    }

    public void lock(Long companyId) {
        orgs.lockPurchasing("po-purchasing:" + companyId);
    }

    @Transactional(readOnly = true)
    public Map<Long, PurOrgDTO> organizationsForDocuments(RequestContext context, Set<Long> ids) {
        return forDocuments(ids, keys -> catalog.purOrgsByIds(context, keys),
                keys -> {
                    try (Stream<BasePurOrg> rows = orgs.findByIds(context.getCompanyId(), keys)) {
                        return rows.collect(Collectors.toMap(BasePurOrg::getId, BasePurOrg::getCode));
                    }
                }, codes -> catalog.purOrgsByCodes(context, codes));
    }

    @Transactional(readOnly = true)
    public Map<Long, PurGroupDTO> groupsForDocuments(RequestContext context, Set<Long> ids) {
        return forDocuments(ids, keys -> catalog.purGroupsByIds(context, keys),
                keys -> {
                    try (Stream<BasePurGroup> rows = groups.findByIds(context.getCompanyId(), keys)) {
                        return rows.collect(Collectors.toMap(BasePurGroup::getId, BasePurGroup::getCode));
                    }
                }, codes -> catalog.purGroupsByCodes(context, codes));
    }

    private static <T> Map<Long, T> forDocuments(Set<Long> ids, Function<Set<Long>, Map<Long, T>> byId,
                                                 Function<Set<Long>, Map<Long, String>> legacyCodes, Function<Set<String>, Map<String, T>> byCode) {
        if (ids == null || ids.isEmpty()) return Map.of();
        Map<Long, T> result = new HashMap<>(byId.apply(ids));
        Set<Long> missing = new HashSet<>(ids);
        missing.removeAll(result.keySet());
        if (missing.isEmpty()) return result;

        // PO chỉ dùng ID/mã cũ để tìm bản ghi tương ứng. Dữ liệu hiển thị luôn lấy từ MD.
        Map<Long, String> aliases = legacyCodes.apply(missing);
        if (aliases.isEmpty()) return result;
        Map<String, T> resolved = byCode.apply(new HashSet<>(aliases.values()));
        aliases.forEach((id, code) -> {
            T row = resolved.get(code);
            if (row != null) result.put(id, row);
        });
        return result;
    }

    public List<Long> organizations(RequestContext context, List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        Map<Long, PurOrgDTO> source = catalog.purOrgsByIds(context, Set.copyOf(ids));
        reportMissing(context, ids, source);
        Set<String> codes = source.values().stream().map(PurOrgDTO::getCode).collect(Collectors.toSet());
        Map<String, PurOrg> local = orgs.findByCompanyIdAndCodeIn(context.getCompanyId(), codes).stream()
                .collect(Collectors.toMap(PurOrg::getCode, Function.identity()));
        return ids.stream().filter(source::containsKey).map(id -> local.containsKey(source.get(id).getCode())
                ? local.get(source.get(id).getCode()).getId() : id).toList();
    }

    public Long organizationParent(RequestContext context, Long id) {
        if (id == null || id <= 0) return id;
        List<Long> resolved = organizations(context, List.of(id));
        return resolved.isEmpty() ? null : resolved.getFirst();
    }

    public Long groupParent(RequestContext context, Long id) {
        if (id == null || id <= 0) return id;
        Map<Long, PurGroupDTO> source = catalog.purGroupsByIds(context, Set.of(id));
        reportMissing(context, Set.of(id), source);
        if (!source.containsKey(id)) return null;
        List<PurGroup> local = groups.findByCompanyIdAndCodeIn(context.getCompanyId(), Set.of(source.get(id).getCode()));
        return local.isEmpty() ? id : local.getFirst().getId();
    }

    private static void reportMissing(RequestContext context, Collection<Long> ids, Map<Long, ?> rows) {
        List<Long> missing = ids.stream().filter(id -> !rows.containsKey(id) || Objects.isNull(rows.get(id))).toList();
        if (!missing.isEmpty()) {
            // Nguồn xác nhận bản ghi đã mất: bỏ gán để quản trị có thể chọn và đồng bộ lại sau.
            log.warn("Purchasing mirror removes missing source references: companyId={}, ids={}", context.getCompanyId(), missing);
        }
    }
}
