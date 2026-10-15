package com.xdp.po.repository;

import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/** Mot HQL UNION cho moi Item va bay nguon; khong query theo dong hoac theo nguon. */
@Repository
@RequiredArgsConstructor
public class ItemUsageRepository {

    public static final Set<String> SOURCES = Set.of(
            "PR", "PO", "GR", "PRICE_LIST", "ITEM_PRICE_BANK", "REF_USAGE", "QUOTATION");
    public static final Set<String> DOCUMENT_SOURCES = Set.of("PR", "PO", "GR", "QUOTATION");
    private static final Map<ApplicationConstants.BusinessType, String> REFERENCE_ENTITIES = Map.of(
            ApplicationConstants.BusinessType.PR, "PrTransaction",
            ApplicationConstants.BusinessType.PO, "PoTransaction",
            ApplicationConstants.BusinessType.GR, "GrTransaction",
            ApplicationConstants.BusinessType.PRICE_LIST, "PriceListTransaction",
            ApplicationConstants.BusinessType.QUOTATION, "QuotationDetail");
    private static final String USAGE_QUERY = buildQuery();
    private static final String DOCUMENT_QUERY = String.join(" UNION ALL ",
            documentDetailBranch("PrTransaction", "PrHeader", "headerId"),
            documentDetailBranch("PoTransaction", "PoHeader", "headerId"),
            documentDetailBranch("GrTransaction", "GrHeader", "headerId"),
            documentDetailBranch("QuotationDetail", "Quotation", "quotationId"));

    private final EntityManager entityManager;

    public Map<String, Boolean> check(Long companyId, Long itemId) {
        return checkBatch(companyId, Set.of(itemId)).get(itemId);
    }

    /** Thuc thi mot query cho ca tap ID; vong lap chi bind tham so va map ket qua. */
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
            // Bind khong thuc thi query; toan bo SQL chi chay tai getResultList.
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

    public record Document(String code, Integer status) {
    }

    /** Mot query lay toi da mot phieu moi nguon/Item; code va status luon cung dong. */
    public Map<Long, Document> findBlockingDocuments(Long companyId, Set<Long> itemIds) {
        if (itemIds.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = entityManager.createQuery(DOCUMENT_QUERY, Object[].class)
                .setParameter("companyId", companyId).setParameter("itemIds", itemIds)
                .setParameter("statuses", List.of(ApplicationConstants.STATUS_APPROVED,
                        ApplicationConstants.STATUS_PENDING, ApplicationConstants.STATUS_NEW))
                .getResultList();
        Map<Long, Document> result = new LinkedHashMap<>();
        for (Object[] row : rows) {
            Document document = new Document((String) row[1], (Integer) row[2]);
            result.merge((Long) row[0], document, (first, second) ->
                    Comparator.nullsLast(String::compareTo).compare(first.code(), second.code()) <= 0
                            ? first : second);
        }
        return result;
    }

    private static String documentDetailBranch(String line, String header, String headerId) {
        // Window chi xep hang trong DB; khong tai tat ca phieu len JVM de tim mot vi du.
        return "SELECT d.itemId, d.code, d.status FROM (SELECT t.itemId AS itemId, h.code AS code, "
                + "h.status AS status, ROW_NUMBER() OVER (PARTITION BY t.itemId ORDER BY h.code, h.id) AS rn "
                + "FROM " + line + " t JOIN " + header + " h ON h.id = t." + headerId
                + " AND h.companyId = t.companyId WHERE t.companyId = :companyId AND t.itemId IN :itemIds"
                + " AND h.status IN :statuses) d WHERE d.rn = 1";
    }

    private static String buildQuery() {
        // DISTINCT tung nhanh gioi han so dong; map gan true nen khong can loai trung giua cac nhanh.
        StringJoiner branches = new StringJoiner(" UNION ALL ");
        branches.add(documentBranch("PrTransaction", "PrHeader", "PR"));
        branches.add(documentBranch("PoTransaction", "PoHeader", "PO"));
        branches.add(documentBranch("GrTransaction", "GrHeader", "GR"));
        branches.add(documentBranch("QuotationDetail", "Quotation", "QUOTATION", "quotationId"));
        branches.add(activeBranch("PriceListTransaction", "PRICE_LIST"));
        branches.add(activeBranch("ItemPriceBank", "ITEM_PRICE_BANK"));
        // RefUsage khong co itemId. Ghep ca source/target theo type, transaction
        // va company; ref dang active du chan, khong loc them trang thai header.
        for (Map.Entry<ApplicationConstants.BusinessType, String> entry : REFERENCE_ENTITIES.entrySet()) {
            String typeParameter = ":type" + entry.getKey().name();
            branches.add("SELECT DISTINCT t.itemId, 'REF_USAGE' FROM " + entry.getValue()
                    + " t JOIN RefUsage r ON r.companyId = t.companyId AND ((r.sourceType = "
                    + typeParameter + " AND r.sourceTransId = t.id) OR (r.targetType = "
                    + typeParameter + " AND r.targetTransId = t.id))"
                    + " WHERE t.companyId = :companyId AND t.itemId IN :itemIds AND r.status = :active");
        }
        // Vong lap chi dung HQL tu ten entity co dinh, khong truy cap DB/service.
        return branches.toString();
    }

    private static String documentBranch(String line, String header, String source) {
        return documentBranch(line, header, source, "headerId");
    }

    private static String documentBranch(String line, String header, String source, String headerId) {
        return "SELECT DISTINCT t.itemId, '" + source + "' FROM " + line + " t JOIN " + header
                + " h ON h.id = t." + headerId + " AND h.companyId = t.companyId"
                + " WHERE t.companyId = :companyId AND t.itemId IN :itemIds AND h.status IN :statuses";
    }

    private static String activeBranch(String entity, String source) {
        return "SELECT DISTINCT t.itemId, '" + source + "' FROM " + entity
                + " t WHERE t.companyId = :companyId AND t.itemId IN :itemIds AND t.status = :active";
    }
}
