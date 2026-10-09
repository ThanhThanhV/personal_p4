package com.xdp.po.repository;

import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/** Một HQL UNION cho mọi Item và sáu nguồn; không query theo dòng hoặc theo nguồn. */
@Repository
@RequiredArgsConstructor
public class ItemUsageRepository {

    public static final Set<String> SOURCES = Set.of("PR", "PO", "GR", "PRICE_LIST", "ITEM_PRICE_BANK", "REF_USAGE");
    private static final Map<ApplicationConstants.BusinessType, String> REFERENCE_ENTITIES = Map.of(
            ApplicationConstants.BusinessType.PR, "PrTransaction",
            ApplicationConstants.BusinessType.PO, "PoTransaction",
            ApplicationConstants.BusinessType.GR, "GrTransaction",
            ApplicationConstants.BusinessType.PRICE_LIST, "PriceListTransaction",
            ApplicationConstants.BusinessType.QUOTATION, "QuotationDetail");
    private static final String USAGE_QUERY = buildQuery();

    private final EntityManager entityManager;

    public Map<String, Boolean> check(Long companyId, Long itemId) {
        return checkBatch(companyId, Set.of(itemId)).get(itemId);
    }

    public Map<Long, Map<String, Boolean>> checkBatch(Long companyId, Set<Long> itemIds) {
        if (itemIds.isEmpty()) {
            return Map.of();
        }
        TypedQuery<Object[]> query = entityManager.createQuery(USAGE_QUERY, Object[].class)
                .setParameter("companyId", companyId)
                .setParameter("itemIds", itemIds)
                .setParameter("statuses", List.of(ApplicationConstants.STATUS_APPROVED,
                        ApplicationConstants.STATUS_PENDING, ApplicationConstants.STATUS_NEW))
                .setParameter("active", ApplicationConstants.ENTITY_ACTIVE);
        for (ApplicationConstants.BusinessType type : REFERENCE_ENTITIES.keySet()) {
            // Bind không thực thi query; toàn bộ SQL chỉ chạy tại getResultList.
            query.setParameter("type" + type.name(), type.getValue());
        }
        List<Object[]> rows = query.getResultList();
        Map<Long, Map<String, Boolean>> result = new LinkedHashMap<>();
        for (Long itemId : itemIds) {
            Map<String, Boolean> sources = new LinkedHashMap<>();
            for (String source : SOURCES) {
                sources.put(source, false);
            }
            result.put(itemId, sources);
        }
        for (Object[] row : rows) {
            result.get((Long) row[0]).put((String) row[1], true);
        }
        return result;
    }

    private static String buildQuery() {
        StringJoiner branches = new StringJoiner(" UNION ");
        branches.add(documentBranch("PrTransaction", "PrHeader", "PR"));
        branches.add(documentBranch("PoTransaction", "PoHeader", "PO"));
        branches.add(documentBranch("GrTransaction", "GrHeader", "GR"));
        branches.add(activeBranch("PriceListTransaction", "PRICE_LIST"));
        branches.add(activeBranch("ItemPriceBank", "ITEM_PRICE_BANK"));
        // RefUsage không có itemId. Ghép cả source/target theo type, transaction
        // và company; ref đang active đủ chặn, không lọc thêm trạng thái header.
        for (Map.Entry<ApplicationConstants.BusinessType, String> entry : REFERENCE_ENTITIES.entrySet()) {
            String typeParameter = ":type" + entry.getKey().name();
            branches.add("SELECT DISTINCT t.itemId, 'REF_USAGE' FROM " + entry.getValue()
                    + " t JOIN RefUsage r ON r.companyId = t.companyId AND ((r.sourceType = "
                    + typeParameter + " AND r.sourceTransId = t.id) OR (r.targetType = "
                    + typeParameter + " AND r.targetTransId = t.id))"
                    + " WHERE t.companyId = :companyId AND t.itemId IN :itemIds AND r.status = :active");
        }
        // Vòng lặp chỉ dựng HQL từ tên entity cố định, không truy cập DB/service.
        return branches.toString();
    }

    private static String documentBranch(String line, String header, String source) {
        return "SELECT DISTINCT t.itemId, '" + source + "' FROM " + line + " t JOIN " + header
                + " h ON h.id = t.headerId AND h.companyId = t.companyId"
                + " WHERE t.companyId = :companyId AND t.itemId IN :itemIds AND h.status IN :statuses";
    }

    private static String activeBranch(String entity, String source) {
        return "SELECT DISTINCT t.itemId, '" + source + "' FROM " + entity
                + " t WHERE t.companyId = :companyId AND t.itemId IN :itemIds AND t.status = :active";
    }
}
