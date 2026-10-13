package com.xdp.po.repository.custom;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.xdp.po.utils.ApplicationConstants.BusinessType;
import static com.xdp.po.utils.ApplicationConstants.ENTITY_ACTIVE;
import static com.xdp.po.utils.ApplicationConstants.ENTITY_INACTIVE;
import static com.xdp.po.utils.ApplicationConstants.STATUS_APPROVED;
import static com.xdp.po.utils.ApplicationConstants.STATUS_CANCELLED;
import static com.xdp.po.utils.ApplicationConstants.ValidationCode;
import static com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType;

/** Native SQL chi doc schema PO. COUNT va trang dung cung predicate kha dung. */
@Repository
@RequiredArgsConstructor
public class GrInvRefRepo {

    private final EntityManager entityManager;

    @Value("${DB_SCHEMA:scm_po_service}")
    private String schema;

    public record UnitKey(Long itemId, String unit) {
    }

    public record Balance(Long id, String headerCode, BigDecimal used, BigDecimal draft, BigDecimal available) {
    }

    private record Sql(String cte, Map<String, Object> params) {
    }

    public Set<UnitKey> units(Long cid, GrInvRefSearch request) {
        Sql sql = sourceSql(cid, request);
        String select = """
                SELECT DISTINCT item_id, UPPER(TRIM(unit)) FROM sources
                UNION
                SELECT DISTINCT s.item_id, UPPER(TRIM(CASE
                    WHEN u.base_quantity IS NOT NULL AND NULLIF(TRIM(u.base_unit), '') IS NOT NULL
                    THEN u.base_unit ELSE u.unit END))
                FROM sources s JOIN %s u
                    ON u.company_id=:cid AND u.source_trans_id=s.id AND u.source_code=s.source_header_code
                    AND u.source_type=:grUsageType AND u.target_type=:invUsageType AND u.status=:active
                    AND (:receipt='' OR u.target_code<>:receipt)
                UNION
                SELECT DISTINCT s.item_id, UPPER(TRIM(d.unit))
                FROM sources s JOIN drafts d ON d.source_id=s.id AND d.source_code=s.source_header_code
                """.formatted(table("ref_usage"));
        return rows(query(sql, select)).stream()
                .map(row -> new UnitKey(((Number) row[0]).longValue(), (String) row[1]))
                .collect(Collectors.toSet());
    }

    public Page<GrHeader> headers(
            Long cid,
            GrInvRefSearch request,
            Map<UnitKey, BigDecimal> rates,
            Pageable page
    ) {
        Sql sql = balanceSql(cid, request, rates);
        String predicate = " FROM " + table("gr_header") + " h WHERE h.company_id=:cid "
                + "AND EXISTS (SELECT 1 FROM balances b WHERE b.header_id=h.id AND b.available_quantity>0)";
        long total = ((Number) query(sql, "SELECT COUNT(*)" + predicate).getSingleResult()).longValue();

        // Loc available truoc LIMIT/OFFSET; COUNT dung cung predicate de khong mat phieu o trang sau.
        // Mapping entity chi de chuyen DTO; khong tra entity ra API.
        Query data = entityManager.createNativeQuery(sql.cte() + " SELECT h.*" + predicate + " ORDER BY h.id", GrHeader.class);
        bind(data, sql.params());
        data.setFirstResult(Math.toIntExact(page.getOffset())).setMaxResults(page.getPageSize());
        List<GrHeader> result = mapped(data, GrHeader.class);
        return new PageImpl<>(result, page, total);
    }

    public Page<Balance> lines(
            Long cid,
            GrInvRefSearch request,
            Map<UnitKey, BigDecimal> rates,
            Pageable page
    ) {
        Sql sql = balanceSql(cid, request, rates);
        String predicate = " FROM balances WHERE available_quantity>0";
        long total = ((Number) query(sql, "SELECT COUNT(*)" + predicate).getSingleResult()).longValue();

        // Dung cung tap balances cho COUNT va LIMIT/OFFSET de total dung voi content.
        Query data = query(sql, "SELECT id, source_header_code, used_quantity, draft_quantity, available_quantity"
                + predicate + " ORDER BY id");
        data.setFirstResult(Math.toIntExact(page.getOffset())).setMaxResults(page.getPageSize());
        List<Balance> result = rows(data).stream()
                .map(row -> new Balance(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (BigDecimal) row[2],
                        (BigDecimal) row[3],
                        (BigDecimal) row[4]))
                .toList();
        return new PageImpl<>(result, page, total);
    }

    public List<GrTransaction> transactions(Long cid, Set<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        Query query = entityManager.createNativeQuery("SELECT t.* FROM " + table("gr_transaction")
                        + " t WHERE t.company_id=:cid AND t.id IN (:ids)", GrTransaction.class)
                .setParameter("cid", cid).setParameter("ids", ids);
        return mapped(query, GrTransaction.class);
    }

    private Sql sourceSql(Long cid, GrInvRefSearch request) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("cid", cid);
        params.put("grType", BusinessType.GR_PO.getValue());
        params.put("grUsageType", BusinessType.GR.getValue());
        params.put("invUsageType", TransactionType.INV_GR.getValue());
        params.put("approved", STATUS_APPROVED);
        params.put("inactive", ENTITY_INACTIVE);
        params.put("cancelled", STATUS_CANCELLED);
        params.put("active", ENTITY_ACTIVE);
        params.put("receipt", text(request.getReceiptCode()));
        params.put("grCode", text(request.getGrCode()));
        params.put("keyword", text(request.getKeyword()));
        params.put("site", request.getSiteId() == null ? -1L : request.getSiteId());

        String reserved = "";
        if (!request.getReservedCodes().isEmpty()) {
            params.put("reserved", request.getReservedCodes());
            reserved = " AND h.code NOT IN (:reserved)";
        }

        // Header so huu trang thai phe duyet; dong cu NEW van hop le khi header da duyet.
        // Ref PO phai day du va tro dung tenant/header/item; GR khong PO van duoc chon.
        String sources = """
                WITH sources AS (
                    SELECT t.*, h.code AS source_header_code
                    FROM %s t JOIN %s h ON h.id=t.header_id AND h.company_id=t.company_id
                    WHERE h.company_id=:cid AND h.status=:approved AND h.trans_type=:grType
                        AND t.status NOT IN (:inactive,:cancelled) AND t.quantity>0
                        AND (NULLIF(TRIM(t.header_code),'') IS NULL OR t.header_code=h.code)
                        AND (:grCode='' OR h.code=:grCode)
                        AND (:keyword='' OR LOWER(h.code) LIKE CONCAT('%%',LOWER(:keyword),'%%'))
                        AND (:site=-1 OR t.site_id=:site) %s
                        AND ((t.ref_id IS NULL AND NULLIF(TRIM(t.ref_header_code),'') IS NULL) OR EXISTS (
                            SELECT 1 FROM %s p JOIN %s ph ON ph.id=p.header_id AND ph.company_id=p.company_id
                            WHERE p.company_id=:cid AND p.id=t.ref_id AND ph.code=t.ref_header_code
                                AND p.item_id=t.item_id AND p.status NOT IN (:inactive,:cancelled)
                                AND ph.status NOT IN (:inactive,:cancelled)))
                ), drafts(source_id,source_code,quantity,unit) AS (
                """.formatted(table("gr_transaction"), table("gr_header"), reserved,
                table("po_transaction"), table("po_header"));

        // VALUES dung bind parameter; snapshot nhap phai khop ca ID dong va ma GR.
        List<String> values = new ArrayList<>();
        for (int i = 0; i < request.getDrafts().size(); i++) {
            RefUsagePoDTO draft = request.getDrafts().get(i);
            values.add("(CAST(:did" + i + " AS bigint),CAST(:dcode" + i + " AS varchar),"
                    + decimalCast("dqty" + i, draft.getQuantity()) + ",CAST(:dunit" + i + " AS varchar))");
            params.put("did" + i, draft.getSourceTransId());
            params.put("dcode" + i, draft.getSourceCode());
            params.put("dqty" + i, draft.getQuantity());
            params.put("dunit" + i, draft.getUnit());
        }

        String drafts = values.isEmpty()
                ? "SELECT CAST(NULL AS bigint),CAST(NULL AS varchar),CAST(0 AS numeric),CAST(NULL AS varchar) WHERE 1=0"
                : "VALUES " + String.join(",", values);
        return new Sql(sources + drafts + ")", params);
    }

    private Sql balanceSql(Long cid, GrInvRefSearch request, Map<UnitKey, BigDecimal> rates) {
        Sql source = sourceSql(cid, request);
        Map<String, Object> params = new LinkedHashMap<>(source.params());
        List<String> values = new ArrayList<>();
        int i = 0;
        for (Map.Entry<UnitKey, BigDecimal> entry : rates.entrySet()) {
            values.add("(CAST(:rid" + i + " AS bigint),CAST(:runit" + i + " AS varchar),"
                    + decimalCast("rate" + i, entry.getValue()) + ")");
            params.put("rid" + i, entry.getKey().itemId());
            params.put("runit" + i, entry.getKey().unit());
            params.put("rate" + i, entry.getValue());
            i++;
        }

        // Quy ve cung don vi truoc SUM, sau do tra luong theo don vi dong GR nguon.
        // Snapshot base tren usage duoc uu tien de khong quy doi lai bang cau hinh da thay doi.
        String cte = source.cte() + """
                , rates(item_id,unit,factor) AS (VALUES %s),
                official AS (
                    SELECT s.id, SUM(CASE
                        WHEN u.base_quantity IS NOT NULL AND NULLIF(TRIM(u.base_unit),'') IS NOT NULL
                        THEN u.base_quantity ELSE u.quantity END * r.factor) AS quantity
                    FROM sources s JOIN %s u
                        ON u.company_id=:cid AND u.source_trans_id=s.id AND u.source_code=s.source_header_code
                        AND u.source_type=:grUsageType AND u.target_type=:invUsageType AND u.status=:active
                        AND (:receipt='' OR u.target_code<>:receipt)
                    JOIN rates r ON r.item_id=s.item_id AND r.unit=UPPER(TRIM(CASE
                        WHEN u.base_quantity IS NOT NULL AND NULLIF(TRIM(u.base_unit),'') IS NOT NULL
                        THEN u.base_unit ELSE u.unit END))
                    GROUP BY s.id
                ), draft_totals AS (
                    SELECT s.id, SUM(d.quantity*r.factor) AS quantity
                    FROM sources s JOIN drafts d ON d.source_id=s.id AND d.source_code=s.source_header_code
                    JOIN rates r ON r.item_id=s.item_id AND r.unit=UPPER(TRIM(d.unit))
                    GROUP BY s.id
                ), balances AS (
                    SELECT s.*, COALESCE(o.quantity,0)/r.factor AS used_quantity,
                        COALESCE(d.quantity,0)/r.factor AS draft_quantity,
                        s.quantity-(COALESCE(o.quantity,0)+COALESCE(d.quantity,0))/r.factor AS available_quantity
                    FROM sources s JOIN rates r ON r.item_id=s.item_id AND r.unit=UPPER(TRIM(s.unit))
                    LEFT JOIN official o ON o.id=s.id LEFT JOIN draft_totals d ON d.id=s.id
                )
                """.formatted(String.join(",", values), table("ref_usage"));
        return new Sql(cte, params);
    }

    private String decimalCast(String parameter, BigDecimal value) {
        // VALUES can kieu ro rang; giu dung scale thuc te, khong lam tron he so quy doi.
        int scale = Math.max(0, value.scale());
        int precision = Math.max(1, value.precision() - value.scale()) + scale;
        if (precision > 1000) {
            throw new BusinessException(ValidationCode.request_invalid);
        }
        return "CAST(:" + parameter + " AS numeric(" + precision + "," + scale + "))";
    }

    private String table(String name) {
        if (schema == null || !schema.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
            throw new IllegalStateException("Invalid PO schema");
        }
        return schema + "." + name;
    }

    private Query query(Sql sql, String select) {
        Query query = entityManager.createNativeQuery(sql.cte() + " " + select);
        bind(query, sql.params());
        return query;
    }

    private void bind(Query query, Map<String, Object> params) {
        Set<String> names = query.getParameters().stream().map(parameter -> parameter.getName())
                .collect(Collectors.toSet());
        params.forEach((key, value) -> {
            if (names.contains(key)) {
                query.setParameter(key, value);
            }
        });
    }

    private List<Object[]> rows(Query query) {
        return mapped(query, Object[].class);
    }

    private <T> List<T> mapped(Query query, Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Object row : query.getResultList()) {
            result.add(type.cast(row));
        }
        return result;
    }

    private static String text(String value) {
        return value == null || "#".equals(value.trim()) ? "" : value.trim();
    }
}
