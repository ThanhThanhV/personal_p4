package com.xdp.po.integration;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.scm.PurGroupDTO;
import com.xdp.md.sdk.dto.scm.PurOrgDTO;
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
