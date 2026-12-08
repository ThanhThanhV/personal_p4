package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.ExecutePurchaseReportRowDTO;
import com.xdp.po.dto.HistoryOrderReportRowDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.dto.projection.PoTransactionRefProjection;
import com.xdp.po.model.PoTransaction;
import com.xdp.scm_po.sdk.dto.PoOpenSupplyDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PoTransactionRepo extends BaseRepo<PoTransaction, Long> {

    @Query(
            value = """
                    SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                        pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                        pot.itemId, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                        pot.promiseDate, pot.unit, pot.quantity, pot.unitCost,
                        pot.discountPercent, pot.discount, pot.finalUnitCost,
                        pot.taxType, pot.taxRate, pot.taxAmount,
                        pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                        pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                        pot.updateBy, pot.version, pot.status, pot.isDiscountItem,
                        NEW com.xdp.po.dto.RemainingInfoDTO(
                             pot.quantity,
                             CAST(COALESCE(g.draftQuantity, 0) AS BigDecimal),
                             CAST(COALESCE(r.usedQuantity, 0) AS BigDecimal),
                             CAST(CASE poh.toleranceType
                                 WHEN 'unlimited' THEN NULL
                                 WHEN 'over_delivery' THEN
                                     (pot.quantity * (1 + COALESCE(poh.toleranceRate, 0) / 100.0))
                                 WHEN 'limited' THEN pot.quantity
                                 WHEN 'missing_delivery' THEN pot.quantity
                                 ELSE pot.quantity
                             END AS BigDecimal)
                        )
                    )
                    FROM PoTransaction pot
                    JOIN PoHeader poh ON pot.headerId = poh.id
                    LEFT JOIN (
                        SELECT grt.refId AS pid,
                               SUM(grt.quantity) AS draftQuantity
                        FROM GrTransaction grt
                        JOIN GrHeader grh ON grh.id = grt.headerId
                        WHERE grt.companyId = :cid AND grh.status = 5
                          AND COALESCE(grt.isDiscountItem, false) = false
                        GROUP BY grt.refId
                    ) g ON g.pid = pot.id
                    LEFT JOIN (
                        SELECT ru.sourceTransId AS pid,
                               SUM(ru.quantity) AS usedQuantity
                        FROM RefUsage ru
                        WHERE ru.companyId = :cid AND ru.status = 1
                          AND ru.sourceType = 'PO' AND ru.targetType = 'GR'
                          AND COALESCE(ru.isDiscountItem, false) = false
                        GROUP BY ru.sourceTransId
                    ) r ON r.pid = pot.id
                    WHERE pot.companyId = :cid
                      AND pot.headerId = :headerId
                      AND (:itemId = -1 OR pot.itemId = :itemId)
                      AND (:siteId = -1 OR pot.siteId = :siteId)
                      AND (:warehouseId = -1 OR pot.warehouseId = :warehouseId)
                      AND (:status = -1 OR pot.status = :status)
                      AND (
                            :remainingStock = FALSE
                            OR
                            (
                                CASE poh.toleranceType
                                    WHEN 'unlimited' THEN TRUE
                                    WHEN 'limited' THEN
                                        (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                                    WHEN 'missing_delivery' THEN
                                        (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                                    WHEN 'over_delivery' THEN
                                        (
                                            ROUND(COALESCE(r.usedQuantity, 0) + COALESCE(g.draftQuantity, 0), 6)
                                            <
                                            ROUND(pot.quantity * (1 + COALESCE(poh.toleranceRate, 0) / 100), 6)
                                        )
                                    ELSE
                                        (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                                END
                            )
                        )
                    ORDER BY pot.id
                    """
    )
    Page<PoTransactionDTO> search(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status,
            Pageable pageable
    );

    // Dong PO dang mo theo item (header da duyet, chua dong, con SL chua nhan qua GR) - dung cho
    // cac service khac (vd MRP SupplyCollectorService) gop Total Supply nguon PO theo item.
    @Query(
            value = """
                    SELECT NEW com.xdp.scm_po.sdk.dto.PoOpenSupplyDTO(
                        pot.id, poh.code, pot.itemId, null, pot.siteId, null, pot.warehouseId, null,
                        pot.unit, pot.promiseDate, pot.quantity,
                        (pot.quantity - COALESCE(u.usedQuantity, 0))
                    )
                    FROM PoTransaction pot
                    JOIN PoHeader poh ON pot.headerId = poh.id
                    LEFT JOIN (
                        SELECT ru.sourceTransId AS pid,
                               SUM(ru.quantity) AS usedQuantity
                        FROM RefUsage ru
                        WHERE ru.companyId = :cid AND ru.sourceType = 'PO' AND ru.targetType = 'GR' AND ru.status = 1
                          AND COALESCE(ru.isDiscountItem, false) = false
                        GROUP BY ru.sourceTransId
                    ) u ON u.pid = pot.id
                    WHERE pot.companyId = :cid
                      AND pot.itemId IN :itemIds
                      AND pot.status = 1
                      AND poh.status = 1
                      AND (poh.orderStatus IS NULL OR poh.orderStatus <> 'close')
                      AND (pot.quantity - COALESCE(u.usedQuantity, 0)) > 0
                    ORDER BY pot.itemId, poh.code
                    """
    )
    Stream<PoOpenSupplyDTO> findOpenSupplyByItemIds(
            @Param("cid") Long cid,
            @Param("itemIds") Set<Long> itemIds
    );

    @Query(
            value = """
                    WITH po_line AS (
                        SELECT
                            pot.id,
                            pot.item_id,
                            pot.site_id,
                            pot.warehouse_id,
                            pot.unit,
                            pot.unit_cost,
                            pot.total_amount,
                            pot.total_amount_after_tax,
                            pot.tax_rate,
                            pot.quantity AS total_quantity,
                            COALESCE(pot.is_discount_item, FALSE) AS is_discount_item,
                            COALESCE(g.draft_quantity, 0) AS draft_quantity,
                            COALESCE(r.used_quantity, 0) AS used_quantity,
                            COALESCE(
                                NULLIF(
                                    pot.data::jsonb -> 'toleranceConfig' ->> 'type',
                                    ''
                                ),
                                poh.tolerance_type,
                                'limited'
                            ) AS tolerance_type,
                            COALESCE(
                                NULLIF(
                                    pot.data::jsonb -> 'toleranceConfig' ->> 'rate',
                                    ''
                                )::numeric,
                                poh.tolerance_rate,
                                0
                            ) AS tolerance_rate,
                            COALESCE(
                                NULLIF(
                                    pot.data::jsonb -> 'toleranceConfig' ->> 'maxQuantity',
                                    ''
                                )::double precision,
                    
                                CASE
                                    WHEN COALESCE(
                                        NULLIF(
                                            pot.data::jsonb -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'unlimited'
                                        THEN NULL
                    
                                    WHEN COALESCE(
                                        NULLIF(
                                            pot.data::jsonb -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'over_delivery'
                                        THEN
                                            pot.quantity * (
                                                1 + (
                                                    COALESCE(
                                                        NULLIF(
                                                            pot.data::jsonb -> 'toleranceConfig' ->> 'rate',
                                                            ''
                                                        )::double precision,
                                                        poh.tolerance_rate,
                                                        0
                                                    ) / 100
                                                )
                                            )
                    
                                    ELSE pot.quantity
                                END
                            ) AS max_allowed_quantity,
                            pot.data
                    
                        FROM {h-schema}po_transaction pot
                        JOIN {h-schema}po_header poh
                          ON poh.id = pot.header_id
                         AND poh.company_id = pot.company_id
                    
                        LEFT JOIN LATERAL (
                            SELECT
                                SUM(grt.quantity) AS draft_quantity
                    
                            FROM {h-schema}gr_transaction grt
                    
                            JOIN {h-schema}gr_header grh
                              ON grh.id = grt.header_id
                             AND grh.company_id = grt.company_id
                    
                            WHERE grt.company_id = :cid
                              AND (grt.is_discount_item IS NULL OR grt.is_discount_item = FALSE)
                              AND grt.ref_id = pot.id
                              AND grh.status = 5
                              AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                    
                        ) g ON TRUE
                    
                        LEFT JOIN LATERAL (
                            SELECT
                                SUM(ru.quantity) AS used_quantity
                    
                            FROM {h-schema}ref_usage ru
                    
                            WHERE ru.company_id = :cid
                              AND (ru.is_discount_item IS NULL OR ru.is_discount_item = FALSE)
                              AND ru.source_type = 'PO'
                              AND ru.target_type = 'GR'
                              AND ru.status = 1
                              AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                              AND ru.source_trans_id = pot.id
                    
                        ) r ON TRUE
                    
                        WHERE pot.company_id = :cid
                          AND pot.header_id = :headerId
                          AND (-1 IN (:itemIds) OR pot.item_id IN (:itemIds))
                          AND (:siteId = -1 OR pot.site_id = :siteId)
                          AND (:warehouseId = -1 OR pot.warehouse_id = :warehouseId)
                          AND (:status = -1 OR pot.status = :status)
                    )
                    
                    SELECT
                        pl.id                       AS id,
                        pl.item_id                  AS itemId,
                        pl.site_id                  AS siteId,
                        pl.warehouse_id             AS warehouseId,
                        pl.unit                     AS unit,
                        pl.unit_cost                AS unitCost,
                        pl.total_amount             AS totalAmount,
                        pl.total_amount_after_tax   AS totalAmountAfterTax,
                        pl.tax_rate                 AS taxRate,
                        pl.tolerance_type           AS toleranceType,
                        pl.tolerance_rate           AS toleranceRate,
                        pl.total_quantity           AS totalQuantity,
                        pl.draft_quantity           AS draftQuantity,
                        pl.used_quantity            AS usedQuantity,
                        pl.max_allowed_quantity     AS maxAllowedQuantity,
                        pl.data                     AS data,
                        pl.is_discount_item        AS isDiscountItem
                    FROM po_line pl
                    WHERE (
                        :remainingStock = FALSE
                        OR (
                            CASE
                                WHEN pl.tolerance_type = 'unlimited'
                                    THEN TRUE
                                ELSE
                                    (
                                        pl.max_allowed_quantity
                                        - pl.draft_quantity
                                        - pl.used_quantity
                                    ) > 0
                            END
                        )
                    )
                    ORDER BY pl.item_id
                    """,

            countQuery = """
                    WITH po_line AS (
                    
                        SELECT
                            pot.id,
                            pot.quantity AS total_quantity,
                            COALESCE(g.draft_quantity, 0) AS draft_quantity,
                            COALESCE(r.used_quantity, 0) AS used_quantity,
                            COALESCE(
                                NULLIF(
                                    pot.data::jsonb -> 'toleranceConfig' ->> 'type',
                                    ''
                                ),
                                poh.tolerance_type,
                                'limited'
                            ) AS tolerance_type,
                            COALESCE(
                                NULLIF(
                                    pot.data::jsonb -> 'toleranceConfig' ->> 'rate',
                                    ''
                                )::numeric,
                                poh.tolerance_rate,
                                0
                            ) AS tolerance_rate,
                            COALESCE(
                                NULLIF(
                                    pot.data::jsonb -> 'toleranceConfig' ->> 'maxQuantity',
                                    ''
                                )::double precision,
                    
                                CASE
                                    WHEN COALESCE(
                                        NULLIF(
                                            pot.data::jsonb -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'unlimited'
                                        THEN NULL
                    
                                    WHEN COALESCE(
                                        NULLIF(
                                            pot.data::jsonb -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'over_delivery'
                                        THEN
                                            pot.quantity * (
                                                1 + (
                                                    COALESCE(
                                                        NULLIF(
                                                            pot.data::jsonb -> 'toleranceConfig' ->> 'rate',
                                                            ''
                                                        )::double precision,
                                                        poh.tolerance_rate,
                                                        0
                                                    ) / 100
                                                )
                                            )
                    
                                    ELSE pot.quantity
                    
                                END
                            ) AS max_allowed_quantity
                    
                        FROM {h-schema}po_transaction pot
                        JOIN {h-schema}po_header poh
                          ON poh.id = pot.header_id
                         AND poh.company_id = pot.company_id
                    
                        LEFT JOIN LATERAL (
                            SELECT
                                SUM(grt.quantity) AS draft_quantity
                    
                            FROM {h-schema}gr_transaction grt
                            JOIN {h-schema}gr_header grh
                              ON grh.id = grt.header_id
                             AND grh.company_id = grt.company_id
                    
                            WHERE grt.company_id = :cid
                              AND (grt.is_discount_item IS NULL OR grt.is_discount_item = FALSE)
                              AND grt.ref_id = pot.id
                              AND grh.status = 5
                               AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                        ) g ON TRUE
                    
                        LEFT JOIN LATERAL (
                            SELECT
                                SUM(ru.quantity) AS used_quantity
                    
                            FROM {h-schema}ref_usage ru
                    
                            WHERE ru.company_id = :cid
                              AND (ru.is_discount_item IS NULL OR ru.is_discount_item = FALSE)
                              AND ru.source_type = 'PO'
                              AND ru.target_type = 'GR'
                              AND ru.status = 1
                              AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                              AND ru.source_trans_id = pot.id
                    
                        ) r ON TRUE
                    
                        WHERE pot.company_id = :cid
                          AND pot.header_id = :headerId
                          AND (-1 IN (:itemIds) OR pot.item_id IN (:itemIds))
                          AND (:siteId = -1 OR pot.site_id = :siteId)
                          AND (:warehouseId = -1 OR pot.warehouse_id = :warehouseId)
                          AND (:status = -1 OR pot.status = :status)
                    )
                    
                    SELECT COUNT(1)
                    FROM po_line pl
                    WHERE (
                        :remainingStock = FALSE
                        OR (
                            CASE
                                WHEN pl.tolerance_type = 'unlimited'
                                    THEN TRUE
                                ELSE
                                    (
                                        pl.max_allowed_quantity
                                        - pl.draft_quantity
                                        - pl.used_quantity
                                    ) > 0
                    
                            END
                        )
                    )
                    """,

            nativeQuery = true
    )
    Page<PoTransactionRefProjection> searchRefForGR(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemIds") Set<Long> itemIds,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status,
            Pageable pageable
    );

    // Dùng chung nguồn và bộ lọc cho dữ liệu/count để các trang tham chiếu không lệch tổng.
    String GR_REFERENCE_SOURCE = """
            WITH
            /* === 1) Lấy danh sách PO liên quan === */
            base_po AS (
                SELECT id
                FROM {h-schema}po_transaction pot
                WHERE pot.company_id = :cid
                  AND pot.header_id = :headerId
                  AND (:itemId = -1 OR pot.item_id = :itemId)
                  AND (:siteId = -1 OR pot.site_id = :siteId)
                  AND (:warehouseId = -1 OR pot.warehouse_id = :warehouseId)
                  AND (:status = -1 OR pot.status = :status)
            ),

            /* === 2) Tổng quantity của PO === */
            po_total AS (
                SELECT
                    pot.id AS ref_id,
                    SUM(pot.quantity) AS total_quantity
                FROM {h-schema}po_transaction pot
                WHERE pot.id IN (SELECT id FROM base_po)
                GROUP BY pot.id
            ),

            /* === 3) Tổng draft GR status=5 theo ref PO === */
            draft_total AS (
                SELECT
                    grt.ref_id AS ref_id,
                    SUM(grt.quantity) AS total_draft
                FROM {h-schema}gr_transaction grt
                JOIN {h-schema}gr_header grh
                    ON grh.id = grt.header_id
                WHERE grh.status = 5
                  AND grt.company_id = :cid AND grh.company_id = :cid
                  AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                  AND grt.ref_id IN (SELECT id FROM base_po)
                GROUP BY grt.ref_id
            ),

            /* === 4) Draft thuộc GR khác === */
            draft_other AS (
                SELECT
                    grt.ref_id AS ref_id,
                    SUM(grt.quantity) AS other_draft
                FROM {h-schema}gr_transaction grt
                JOIN {h-schema}gr_header grh
                    ON grh.id = grt.header_id
                WHERE grh.status = 5
                  AND grt.company_id = :cid AND grh.company_id = :cid
                  AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                  AND grt.ref_id IN (SELECT id FROM base_po)
                  AND grt.header_id <> :headerId
                GROUP BY grt.ref_id
            ),

            /* === 5) Tổng usage PO → GR === */
            used_total AS (
                SELECT
                    ru.source_trans_id AS ref_id,
                    SUM(ru.quantity) AS total_used
                FROM {h-schema}ref_usage ru
                WHERE ru.company_id = :cid AND ru.status = 1
                  AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                  AND ru.source_type = 'PO'
                  AND ru.target_type = 'GR'
                  AND ru.source_trans_id IN (SELECT id FROM base_po)
                GROUP BY ru.source_trans_id
            ),

            /* === 6) Usage thuộc GR khác === */
            used_other AS (
                SELECT
                    ru.source_trans_id AS ref_id,
                    SUM(ru.quantity) AS other_used
                FROM {h-schema}ref_usage ru
                WHERE ru.company_id = :cid AND ru.status = 1
                  AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                  AND ru.source_type = 'PO'
                  AND ru.target_type = 'GR'
                  AND ru.source_trans_id IN (SELECT id FROM base_po)
                  AND ru.target_trans_id NOT IN (
                      SELECT id FROM {h-schema}gr_transaction
                      WHERE header_id = :headerId
                  )
                GROUP BY ru.source_trans_id
            )

            """;

    @Query(
            value = GR_REFERENCE_SOURCE + """
                    SELECT
                        pot.id AS id,
                        pot.code AS code,
                        pot.header_id AS headerId,
                        pot.header_code AS headerCode,
                    
                        pot.ref_id AS refId,
                        pot.ref_code AS refCode,
                        pot.ref_header_code AS refHeaderCode,
                    
                        pot.item_id AS itemId,
                        pot.item_name AS itemName,
                    
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                        pot.promise_date AS promiseDate,
                    
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.unit_cost AS unitCost,
                        pot.discount_percent AS discountPercent,
                        pot.discount AS discount,
                        pot.final_unit_cost AS finalUnitCost,
                    
                        pot.tax_type AS taxType,
                        pot.tax_rate AS taxRate,
                        pot.tax_amount AS taxAmount,
                        pot.total_amount_after_tax AS totalAmountAfterTax,
                        pot.total_amount AS totalAmount,
                    
                        pot.description AS description,
                    
                        pot.company_id AS companyId,
                        pot.create_date AS createDate,
                        pot.create_by AS createBy,
                        pot.modified_date AS modifiedDate,
                        pot.update_by AS updateBy,
                        pot.version AS version,
                        pot.status AS status,
                    
                        /* Remaining Info */
                        COALESCE(p_t.total_quantity, 0) AS totalQuantity,
                        COALESCE(d_t.total_draft, 0) AS draftQuantity,
                        COALESCE(u_t.total_used, 0) AS usedQuantity,
                    
                        GREATEST(COALESCE(d_o.other_draft, 0), 0) AS otherDraftQuantity,
                        GREATEST(COALESCE(u_o.other_used, 0), 0) AS otherUsedQuantity,
                    
                        /* remaining = PO - (totalDraft + totalUsed) */
                        COALESCE(p_t.total_quantity, 0)
                        - COALESCE(d_t.total_draft, 0)
                        - COALESCE(u_t.total_used, 0)
                            AS remainingQuantity
                    
                    FROM {h-schema}po_transaction pot
                    LEFT JOIN po_total p_t ON p_t.ref_id = pot.id
                    LEFT JOIN draft_total d_t ON d_t.ref_id = pot.id
                    LEFT JOIN draft_other d_o ON d_o.ref_id = pot.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = pot.id
                    LEFT JOIN used_other u_o ON u_o.ref_id = pot.id
                    
                    WHERE pot.company_id = :cid
                      AND pot.header_id = :headerId
                      AND (:itemId = -1 OR pot.item_id = :itemId)
                      AND (:siteId = -1 OR pot.site_id = :siteId)
                      AND (:warehouseId = -1 OR pot.warehouse_id = :warehouseId)
                      AND (:status = -1 OR pot.status = :status)
                      AND (
                            :remainingStock = FALSE OR
                            (COALESCE(p_t.total_quantity, 0)
                            - COALESCE(d_t.total_draft, 0)
                            - COALESCE(u_t.total_used, 0)) > 0
                      )
                    ORDER BY pot.id
                    """,
            countQuery = GR_REFERENCE_SOURCE + """
                    SELECT COUNT(*)
                    FROM {h-schema}po_transaction pot
                    LEFT JOIN po_total p_t ON p_t.ref_id = pot.id
                    LEFT JOIN draft_total d_t ON d_t.ref_id = pot.id
                    LEFT JOIN draft_other d_o ON d_o.ref_id = pot.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = pot.id
                    LEFT JOIN used_other u_o ON u_o.ref_id = pot.id

                    WHERE pot.company_id = :cid
                      AND pot.header_id = :headerId
                      AND (:itemId = -1 OR pot.item_id = :itemId)
                      AND (:siteId = -1 OR pot.site_id = :siteId)
                      AND (:warehouseId = -1 OR pot.warehouse_id = :warehouseId)
                      AND (:status = -1 OR pot.status = :status)
                      AND (
                            :remainingStock = FALSE OR
                            (COALESCE(p_t.total_quantity, 0)
                            - COALESCE(d_t.total_draft, 0)
                            - COALESCE(u_t.total_used, 0)) > 0
                      )
                    """,
            nativeQuery = true
    )
    Page<PoTransactionProjection> searchForGR(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, COALESCE(r.usedQuantity, 0), pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, pot.isDiscountItem
            )
            FROM PoTransaction pot
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            LEFT JOIN PrTransaction prt ON prt.id = pot.refId
            LEFT JOIN PrHeader prh ON prh.id = prt.headerId
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO' AND ru.targetType = 'INVOICE_AP'
                GROUP BY ru.sourceTransId
            ) r ON r.sid = pot.id
            WHERE pot.companyId = :cid
              AND ('#' IN (:suppliers) OR poh.supplier IN (:suppliers))
              AND ('#' IN :prHeaderCodes OR prh.code IN :prHeaderCodes)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
              AND (poh.orderDate >= COALESCE(:fromOrderDate, poh.orderDate))
              AND (poh.orderDate <= COALESCE(:toOrderDate, poh.orderDate))
              AND (:remainingStock = false OR (pot.quantity - COALESCE(r.usedQuantity, 0) > 0))
              AND (-1 = :status OR poh.status = :status)
            """)
    Stream<PoTransactionDTO> getListBy(
            @Param("cid") Long cid,
            @Param("suppliers") Set<String> suppliers,
            @Param("prHeaderCodes") Set<String> prHeaderCodes,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            @Param("fromOrderDate") Instant fromOrderDate,
            @Param("toOrderDate") Instant toOrderDate,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId,
                pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, pot.usedQtyAtTime, pot.remainQtyAtTime, pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount,
                pot.description, pot.data,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, poh.sapPoNumber, pot.isDiscountItem
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.headerId = poh.id
            WHERE pot.companyId = :cid
              AND (pot.id IN (:ids))
            """)
    Stream<PoTransactionDTO> getByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query(
            value = """
                     WITH
                        /* 1) Lay toan bo ref_id cua Header hien tai */
                        base_po AS (
                            SELECT DISTINCT id, ref_id
                            FROM {h-schema}po_transaction
                            WHERE company_id = :cid
                              AND header_id = :headerId
                        ),
                    
                        /* 2) So luong Draft cua tat ca PO status=5 chi ref lien quan */
                        draft_other AS (
                            SELECT
                                pot.ref_id,
                                SUM(pot.quantity) AS other_draft_quantity
                            FROM {h-schema}po_transaction pot
                            JOIN {h-schema}po_header poh
                                ON poh.id = pot.header_id
                            WHERE poh.status = 5
                              AND COALESCE(pot.is_discount_item, FALSE) = FALSE
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_po po
                                    WHERE po.ref_id = pot.ref_id AND po.id <> pot.id
                                )
                            GROUP BY pot.ref_id
                        ),
                    
                        /* 3) So luong Draft cua chinh PO hien tai */
                        draft_this AS (
                            SELECT
                                pot.ref_id,
                                pot.header_id,
                                SUM(pot.quantity) AS draft_quantity
                            FROM {h-schema}po_transaction pot
                            JOIN {h-schema}po_header poh
                                ON poh.id = pot.header_id
                            WHERE poh.status = 5
                              AND COALESCE(pot.is_discount_item, FALSE) = FALSE
                              AND pot.header_id = :headerId
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_po po
                                    WHERE po.ref_id = pot.ref_id
                                )
                            GROUP BY pot.ref_id, pot.header_id
                        ),
                    
                        /* 4) Tong USED cua PR → PO chi ref liên quan */
                        used_other AS (
                            SELECT
                                ru.source_trans_id AS ref_id,
                                SUM(ru.quantity) AS other_used_quantity
                            FROM {h-schema}ref_usage ru
                            WHERE ru.source_type = 'PR'
                              AND ru.target_type = 'PO'
                              AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_po po
                                    WHERE po.id <> ru.target_trans_id
                                )
                            GROUP BY ru.source_trans_id
                        ),
                    
                        /* 5) Tong Used thuoc PO hien tai */
                        used_this AS (
                            SELECT
                                ru.source_trans_id AS ref_id,
                                ru.target_trans_id AS pot_id,
                                SUM(ru.quantity) AS used_quantity
                            FROM {h-schema}ref_usage ru
                            WHERE ru.source_type = 'PR'
                              AND ru.target_type = 'PO'
                              AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_po po
                                    WHERE po.ref_id = ru.source_trans_id
                                )
                            GROUP BY ru.source_trans_id, ru.target_trans_id
                        ),
                    
                        /* 6) Tong PR Quantity chi ref lien quan */
                        pr_total AS (
                            SELECT
                                prt.id AS ref_id,
                                SUM(prt.quantity) AS total_quantity
                            FROM {h-schema}pr_transaction prt
                            WHERE EXISTS (
                                    SELECT 1
                                    FROM base_po po
                                    WHERE po.ref_id = prt.id
                                )
                            GROUP BY prt.id
                        )
                    
                    SELECT
                        /* ---- PO Transaction ---- */
                        pot.id AS id,
                        pot.code AS code,
                        pot.header_id AS headerId,
                        pot.header_code AS headerCode,
                    
                        pot.ref_id AS refId,
                        pot.ref_code AS refCode,
                        pot.ref_header_code AS refHeaderCode,
                    
                        pot.item_id AS itemId,
                        pot.item_name AS itemName,
                    
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                        pot.promise_date AS promiseDate,
                    
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.used_qty_at_time AS usedQtyAtTime,
                        pot.remain_qty_at_time AS remainQtyAtTime,
                    
                        pot.unit_cost AS unitCost,
                        pot.discount_percent AS discountPercent,
                        pot.discount AS discount,
                        pot.final_unit_cost AS finalUnitCost,
                    
                        pot.tax_type AS taxType,
                        pot.tax_rate AS taxRate,
                        pot.tax_amount AS taxAmount,
                        pot.total_amount_after_tax AS totalAmountAfterTax,
                        pot.total_amount AS totalAmount,
                        pot.description AS description,
                        pot.data AS data,
                    
                        pot.company_id AS companyId,
                        pot.create_date AS createDate,
                        pot.create_by AS createBy,
                        pot.modified_date AS modifiedDate,
                        pot.update_by AS updateBy,
                        pot.version AS version,
                        pot.status AS status,
                    
                        /* ---- Remaining Info ---- */
                        /* Tong quantity cua PR */
                        COALESCE(pr.total_quantity, 0) AS totalQuantity,
                        /* Draft cua PO hien tai */
                        COALESCE(d_t.draft_quantity, 0) AS draftQuantity,
                        /* Draft tong cua PO khac */
                        COALESCE(d_o.other_draft_quantity, 0) AS otherDraftQuantity,
                        /* Used cua PO hien tai */
                        COALESCE(u_t.used_quantity, 0) AS usedQuantity,
                        /* Used tong cua PO khac */
                        COALESCE(u_o.other_used_quantity, 0) AS otherUsedQuantity,
                        
                        pot.is_discount_item AS isDiscountItem
                    
                    FROM {h-schema}po_transaction pot
                    LEFT JOIN pr_total pr ON pr.ref_id = pot.ref_id
                    LEFT JOIN draft_other d_o ON d_o.ref_id = pot.ref_id
                    LEFT JOIN draft_this d_t ON d_t.ref_id = pot.ref_id AND d_t.header_id = pot.header_id
                    LEFT JOIN used_other u_o ON u_o.ref_id = pot.ref_id
                    LEFT JOIN used_this u_t ON u_t.ref_id = pot.ref_id AND u_t.pot_id = pot.id
                    
                    WHERE pot.company_id = :cid
                      AND pot.header_id = :headerId
                    """,
            nativeQuery = true
    )
    Stream<PoTransactionProjection> findByHeaderId(
            @Param("cid") Long companyId,
            @Param("headerId") Long headerId
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId,
                pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, pot.usedQtyAtTime, pot.remainQtyAtTime, pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount,
                pot.description, pot.data,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, pot.isDiscountItem
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.headerId = poh.id
            WHERE pot.companyId = :cid
              AND (pot.headerId IN :headerIds)
            """)
    Stream<PoTransactionDTO> findByHeaderIds(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds
    );

    Optional<PoTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<PoTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    List<PoTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    Stream<PoTransaction> findByCompanyIdAndHeaderId(Long cid, Long headerId);

    void deleteByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT pot
            FROM PoTransaction pot
            WHERE pot.companyId = :cid
              AND (pot.headerId = :headerId)
              AND (-1 IN :ignoreIds OR pot.id NOT IN :ignoreIds)
            """)
    Stream<PoTransaction> getPoTransactionBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query(
            value = """
                    WITH
                    base_po AS (
                        SELECT
                            pot.id,
                            pot.header_id,
                            pot.company_id
                        FROM {h-schema}po_transaction pot
                        WHERE pot.company_id = :cid
                          AND (:siteId = -1 OR pot.site_id = :siteId)
                          AND pot.header_id IN (:headerIds)
                          AND pot.status = 1
                    ),
                    
                    po_with_tolerance AS (
                        SELECT
                            pot.id AS ref_id,
                    
                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'type',
                                    ''
                                ),
                                poh.tolerance_type,
                                'limited'
                            ) AS tolerance_type,
                    
                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'rate',
                                    ''
                                )::numeric,
                                poh.tolerance_rate,
                                0
                            ) AS tolerance_rate,
                    
                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'maxQuantity',
                                    ''
                                )::double precision,
                                CASE
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'unlimited'
                                        THEN NULL
                    
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'over_delivery'
                                        THEN pot.quantity * (
                                            1 + (
                                                COALESCE(
                                                    NULLIF(
                                                        COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                            -> 'toleranceConfig' ->> 'rate',
                                                        ''
                                                    )::double precision,
                                                    poh.tolerance_rate,
                                                    0
                                                ) / 100
                                            )
                                        )
                    
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'missing_delivery'
                                        THEN pot.quantity * (
                                            1 - (
                                                COALESCE(
                                                    NULLIF(
                                                        COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                            -> 'toleranceConfig' ->> 'rate',
                                                        ''
                                                    )::double precision,
                                                    poh.tolerance_rate,
                                                    0
                                                ) / 100
                                            )
                                        )
                    
                                    ELSE pot.quantity
                                END
                            ) AS max_allowed_quantity
                    
                        FROM {h-schema}po_transaction pot
                        JOIN {h-schema}po_header poh
                          ON poh.id = pot.header_id
                         AND poh.company_id = pot.company_id
                        JOIN base_po bp
                          ON bp.id = pot.id
                    ),
                    
                    po_total AS (
                        SELECT
                            pot.id AS ref_id,
                            SUM(pot.quantity) AS total_quantity
                        FROM {h-schema}po_transaction pot
                        JOIN base_po bp ON bp.id = pot.id
                        GROUP BY pot.id
                    ),
                    
                    draft_total AS (
                        SELECT
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS total_draft
                        FROM {h-schema}gr_transaction grt
                        JOIN {h-schema}gr_header grh
                          ON grh.id = grt.header_id
                         AND grh.company_id = grt.company_id
                        JOIN base_po bp
                          ON bp.id = grt.ref_id
                        WHERE grh.status = 5
                          AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                        GROUP BY grt.ref_id
                    ),
                    
                    used_total AS (
                        SELECT
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS total_used
                        FROM {h-schema}ref_usage ru
                        JOIN base_po bp
                          ON bp.id = ru.source_trans_id
                        WHERE ru.company_id = :cid
                          AND ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.status = 1
                          AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                        GROUP BY ru.source_trans_id
                    )
                    
                    SELECT
                        pot.id AS id,
                        pot.code AS code,
                        pot.header_id AS headerId,
                        pot.header_code AS headerCode,
                    
                        pot.ref_id AS refId,
                        pot.ref_code AS refCode,
                        pot.ref_header_code AS refHeaderCode,
                    
                        pot.item_id AS itemId,
                        pot.item_name AS itemName,
                    
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                        pot.promise_date AS promiseDate,
                    
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.unit_cost AS unitCost,
                        pot.discount_percent AS discountPercent,
                        pot.discount AS discount,
                        pot.final_unit_cost AS finalUnitCost,
                    
                        pot.tax_type AS taxType,
                        pot.tax_rate AS taxRate,
                        pot.tax_amount AS taxAmount,
                        pot.total_amount_after_tax AS totalAmountAfterTax,
                        pot.total_amount AS totalAmount,
                    
                        pot.description AS description,
                        CAST(pot.data AS text) AS data,
                    
                        pot.company_id AS companyId,
                        pot.create_date AS createDate,
                        pot.create_by AS createBy,
                        pot.modified_date AS modifiedDate,
                        pot.update_by AS updateBy,
                        pot.version AS version,
                        pot.status AS status,
                        COALESCE(pot.is_discount_item, FALSE) AS is_discount_item,
                    
                        COALESCE(p_t.total_quantity, 0) AS totalQuantity,
                        COALESCE(d_t.total_draft, 0) AS draftQuantity,
                        COALESCE(u_t.total_used, 0) AS usedQuantity,
                    
                        pwt.tolerance_type AS toleranceType,
                        pwt.tolerance_rate AS toleranceRate,
                        pwt.max_allowed_quantity AS maxAllowedQuantity
                    
                    FROM {h-schema}po_transaction pot
                    JOIN base_po bp ON bp.id = pot.id
                    JOIN po_with_tolerance pwt ON pwt.ref_id = pot.id
                    
                    LEFT JOIN po_total p_t ON p_t.ref_id = pot.id
                    LEFT JOIN draft_total d_t ON d_t.ref_id = pot.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = pot.id
                    
                    WHERE (
                        :remainingStock = FALSE
                        OR (
                            CASE
                                WHEN pwt.tolerance_type = 'unlimited' THEN TRUE
                                ELSE
                                    (
                                        pwt.max_allowed_quantity
                                        - COALESCE(d_t.total_draft, 0)
                                        - COALESCE(u_t.total_used, 0)
                                    ) > 0
                            END
                        )
                    )
                    
                    ORDER BY pot.id
                    """,
            nativeQuery = true
    )
    Stream<PoTransactionProjection> getListDataByHeaderIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("headerIds") Set<Long> headerIds,
            @Param("remainingStock") boolean remainingStock
    );

    @Query(
            value = """
                    WITH
                    base_po AS MATERIALIZED (
                        SELECT
                            pot.id,
                            pot.header_id,
                            pot.company_id
                        FROM {h-schema}po_transaction pot
                        WHERE pot.company_id = :cid
                          AND (:siteId = -1 OR pot.site_id = :siteId)
                          AND (-1 IN (:transactionIds) OR pot.id IN (:transactionIds))
                          AND pot.status = 1
                    ),
                    
                    po_with_tolerance AS MATERIALIZED (
                        SELECT
                            pot.id AS ref_id,
                    
                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'type',
                                    ''
                                ),
                                poh.tolerance_type,
                                'limited'
                            ) AS tolerance_type,
                    
                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'rate',
                                    ''
                                )::numeric,
                                poh.tolerance_rate,
                                0
                            ) AS tolerance_rate,
                    
                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'maxQuantity',
                                    ''
                                )::double precision,
                                CASE
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'unlimited'
                                        THEN NULL
                    
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'over_delivery'
                                        THEN pot.quantity * (
                                            1 + (
                                                COALESCE(
                                                    NULLIF(
                                                        COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                            -> 'toleranceConfig' ->> 'rate',
                                                        ''
                                                    )::double precision,
                                                    poh.tolerance_rate,
                                                    0
                                                ) / 100
                                            )
                                        )
                    
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'missing_delivery'
                                        THEN pot.quantity * (
                                            1 - (
                                                COALESCE(
                                                    NULLIF(
                                                        COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                            -> 'toleranceConfig' ->> 'rate',
                                                        ''
                                                    )::double precision,
                                                    poh.tolerance_rate,
                                                    0
                                                ) / 100
                                            )
                                        )
                    
                                    ELSE pot.quantity
                                END
                            ) AS max_allowed_quantity
                    
                        FROM {h-schema}po_transaction pot
                        JOIN {h-schema}po_header poh
                          ON poh.id = pot.header_id
                         AND poh.company_id = pot.company_id
                        JOIN base_po bp
                          ON bp.id = pot.id
                    ),
                    
                    po_total AS MATERIALIZED (
                        SELECT
                            pot.id AS ref_id,
                            SUM(pot.quantity) AS total_quantity
                        FROM {h-schema}po_transaction pot
                        JOIN base_po bp ON bp.id = pot.id
                        GROUP BY pot.id
                    ),
                    
                    draft_total AS MATERIALIZED (
                        SELECT
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS total_draft
                        FROM {h-schema}gr_transaction grt
                        JOIN {h-schema}gr_header grh
                          ON grh.id = grt.header_id
                         AND grh.company_id = grt.company_id
                        JOIN base_po bp
                          ON bp.id = grt.ref_id
                        WHERE grh.status = 5
                          AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                        GROUP BY grt.ref_id
                    ),
                    
                    draft_other AS MATERIALIZED (
                        SELECT
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS other_draft
                        FROM {h-schema}gr_transaction grt
                        JOIN {h-schema}gr_header grh
                          ON grh.id = grt.header_id
                         AND grh.company_id = grt.company_id
                        JOIN base_po bp
                          ON bp.id = grt.ref_id
                        WHERE grh.status = 5
                          AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                        GROUP BY grt.ref_id
                    ),
                    
                    used_total AS MATERIALIZED (
                        SELECT
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS total_used
                        FROM {h-schema}ref_usage ru
                        JOIN base_po bp
                          ON bp.id = ru.source_trans_id
                        WHERE ru.company_id = :cid
                          AND ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.status = 1
                          AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                        GROUP BY ru.source_trans_id
                    ),
                    
                    used_other AS MATERIALIZED (
                        SELECT
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS other_used
                        FROM {h-schema}ref_usage ru
                        JOIN base_po bp
                          ON bp.id = ru.source_trans_id
                        WHERE ru.company_id = :cid
                          AND ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.status = 1
                          AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                        GROUP BY ru.source_trans_id
                    )
                    
                    SELECT
                        pot.id AS id,
                        pot.code AS code,
                        pot.header_id AS headerId,
                        pot.header_code AS headerCode,
                    
                        pot.ref_id AS refId,
                        pot.ref_code AS refCode,
                        pot.ref_header_code AS refHeaderCode,
                    
                        pot.item_id AS itemId,
                        pot.item_name AS itemName,
                    
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                        pot.promise_date AS promiseDate,
                    
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.unit_cost AS unitCost,
                        pot.discount_percent AS discountPercent,
                        pot.discount AS discount,
                        pot.final_unit_cost AS finalUnitCost,
                    
                        pot.tax_type AS taxType,
                        pot.tax_rate AS taxRate,
                        pot.tax_amount AS taxAmount,
                        pot.total_amount_after_tax AS totalAmountAfterTax,
                        pot.total_amount AS totalAmount,
                    
                        pot.description AS description,
                        CAST(pot.data AS text) AS data,
                    
                        pot.company_id AS companyId,
                        pot.create_date AS createDate,
                        pot.create_by AS createBy,
                        pot.modified_date AS modifiedDate,
                        pot.update_by AS updateBy,
                        pot.version AS version,
                        pot.status AS status,
                        COALESCE(pot.is_discount_item, FALSE) AS is_discount_item,
                    
                        COALESCE(p_t.total_quantity, 0) AS totalQuantity,
                        COALESCE(d_t.total_draft, 0) AS draftQuantity,
                        COALESCE(u_t.total_used, 0) AS usedQuantity,
                    
                        GREATEST(COALESCE(d_o.other_draft, 0), 0) AS otherDraftQuantity,
                        GREATEST(COALESCE(u_o.other_used, 0), 0) AS otherUsedQuantity,
                    
                        CASE
                            WHEN pwt.tolerance_type = 'unlimited' THEN NULL
                            ELSE
                                pwt.max_allowed_quantity
                                - COALESCE(d_t.total_draft, 0)
                                - COALESCE(u_t.total_used, 0)
                        END AS remainingQuantity,
                    
                        pwt.tolerance_type AS toleranceType,
                        pwt.tolerance_rate AS toleranceRate,
                        pwt.max_allowed_quantity AS maxAllowedQuantity
                    
                    FROM {h-schema}po_transaction pot
                    JOIN base_po bp ON bp.id = pot.id
                    JOIN po_with_tolerance pwt ON pwt.ref_id = pot.id
                    
                    LEFT JOIN po_total p_t ON p_t.ref_id = pot.id
                    LEFT JOIN draft_total d_t ON d_t.ref_id = pot.id
                    LEFT JOIN draft_other d_o ON d_o.ref_id = pot.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = pot.id
                    LEFT JOIN used_other u_o ON u_o.ref_id = pot.id
                    
                    WHERE (
                        :remainingStock = FALSE
                        OR (
                            CASE
                                WHEN pwt.tolerance_type = 'unlimited' THEN TRUE
                                ELSE
                                    (
                                        pwt.max_allowed_quantity
                                        - COALESCE(d_t.total_draft, 0)
                                        - COALESCE(u_t.total_used, 0)
                                    ) > 0
                            END
                        )
                    )
                    
                    ORDER BY pot.id
                    """,
            nativeQuery = true
    )
    Stream<PoTransactionProjection> getListDataByTransactionIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("transactionIds") Set<Long> transactionIds,
            @Param("remainingStock") boolean remainingStock
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId,
                pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, pot.usedQtyAtTime, pot.remainQtyAtTime, pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount,
                pot.description, pot.data,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, pot.isDiscountItem
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.headerId = poh.id
            WHERE pot.companyId = :cid
              AND (poh.code = :poHeaderCode)
              AND (-1 = :status OR pot.status = :status)
            """)
    Stream<PoTransactionDTO> getPoTransactionBy(
            @Param("cid") Long cid,
            @Param("poHeaderCode") String poHeaderCode,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId,
                pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, pot.usedQtyAtTime, pot.remainQtyAtTime, pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount,
                pot.description, pot.data,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, pot.isDiscountItem
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.headerId = poh.id
            WHERE pot.companyId = :cid
              AND (-1 = :headerId OR pot.headerId = :headerId)
              AND (-1 IN :ids OR pot.id IN :ids)
              AND (-1 IN :headerIds OR pot.headerId IN :headerIds)
              AND (-1 = :status OR pot.status = :status)
            """)
    Stream<PoTransactionDTO> getPoTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ids") Set<Long> ids,
            @Param("headerIds") Set<Long> headerIds,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId,
                pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, pot.usedQtyAtTime, pot.remainQtyAtTime, pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount,
                pot.description, pot.data,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, pot.isDiscountItem
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.headerId = poh.id
            WHERE pot.companyId = :cid
              AND (-1 = :headerId OR poh.id = :headerId)
              AND (-1 IN :ignoreIds OR pot.id NOT IN :ignoreIds)
            """)
    Stream<PoTransactionDTO> getPoTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
                SELECT pot.itemId
                FROM PoTransaction pot
                WHERE pot.companyId = :cid
                  AND (:headerId IS NULL OR pot.headerId = :headerId)
            """)
    Set<Long> getItemIdsByHeaderId(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId
    );

    @Query("""
            SELECT poh.code
            FROM PoHeader poh
            JOIN PoTransaction pot ON pot.headerId = poh.id
            WHERE poh.companyId = :cid
              AND poh.code IN :sourceCodes
              AND poh.status = 1
              AND pot.status = 1
              AND pot.id NOT IN :sourceTransIds
            GROUP BY poh.code
            """)
    Set<String> findPoHeaderCodesHasTransactionNotUsed(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes,
            @Param("sourceTransIds") Set<Long> sourceTransIds
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query(value = """
            UPDATE {h-schema}po_transaction pot
            SET
                used_qty_at_time   = x.used,
                remain_qty_at_time = x.remain
            FROM (
                SELECT
                    pot.id AS pot_id,
                    COALESCE(SUM(ru.quantity), 0) AS used,
                    prt.quantity - COALESCE(SUM(ru.quantity), 0) AS remain
                FROM {h-schema}po_header poh
                JOIN {h-schema}po_transaction pot
                    ON pot.header_id = poh.id
                JOIN {h-schema}pr_transaction prt
                    ON prt.id = pot.ref_id
                LEFT JOIN {h-schema}ref_usage ru
                    ON ru.source_type = 'PR' AND ru.target_type = 'PO'
                    AND ru.source_code = pot.ref_header_code
                    AND ru.source_trans_id = pot.ref_id
                    AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                WHERE poh.status = 5
                  AND poh.company_id = :cid
                  AND pot.ref_header_code IN (:refHeaderCodes)
                GROUP BY pot.id, prt.quantity
            ) x
            WHERE pot.id = x.pot_id
            """,
            nativeQuery = true)
    int updateUsedRemainQtyAtTime(
            @Param("cid") Long cid,
            @Param("refHeaderCodes") Set<String> refHeaderCodes
    );

    @Modifying
    @Transactional
    @Query("""
                UPDATE PoTransaction t
                SET t.status = :status
                WHERE t.companyId = :companyId
                   AND t.headerId = :headerId
            """)
    int updateStatus(
            @Param("companyId") Long companyId,
            @Param("headerId") Long headerId,
            @Param("status") Integer status
    );

    Stream<PoTransaction> findByCompanyIdAndRefCodeIn(Long cid, Set<String> refCodes);

    @Query("""
            SELECT pot FROM PoTransaction pot
            JOIN PoHeader poh ON pot.headerId = poh.id
            WHERE pot.companyId = :cid
              AND pot.refId IN :prTransactionIds
              AND pot.status = 1
              AND poh.status <> 4
            """)
    List<PoTransaction> findActiveByPrTransactionIds(
            @Param("cid") Long cid,
            @Param("prTransactionIds") Collection<Long> prTransactionIds
    );

    @Query("""
            SELECT CASE WHEN COUNT(pot) > 0 THEN true ELSE false END
            FROM PoTransaction pot
            JOIN PoHeader poh ON poh.id = pot.headerId
            WHERE pot.companyId = :cid
              AND pot.refId IN :refIds
              AND pot.refHeaderCode = :refHeaderCode
              AND poh.status <> 4
            """)
    boolean existsActiveReferenceToPr(
            @Param("cid") Long cid,
            @Param("refIds") Set<Long> refIds,
            @Param("refHeaderCode") String refHeaderCode
    );

    List<PoTransaction> findByHeaderIdInAndCompanyId(Collection<Long> headerIds, Long companyId);

    List<PoTransaction> findByHeaderCodeInAndCompanyId(Collection<String> headerCodes, Long companyId);

    @Query("""
            SELECT pot
            FROM PoTransaction pot
            WHERE pot.companyId = :cid
              AND pot.headerId IN :headerIds
              AND (-1 IN :warehouseIds OR pot.warehouseId IN :warehouseIds)
              AND (-1 IN :itemIds OR pot.itemId IN :itemIds)
            """)
    List<PoTransaction> searchForHistoryOrderReport(
            @Param("cid") Long cid,
            @Param("headerIds") Collection<Long> headerIds,
            @Param("warehouseIds") Set<Long> warehouseIds,
            @Param("itemIds") Set<Long> itemIds
    );

    @Query(
            value = """
                    SELECT NEW com.xdp.po.dto.ExecutePurchaseReportRowDTO(
                        poh.orderDate, poh.code, poh.type, poh.supplier, poh.currency, poh.exchangeRate, poh.status,
                        pot.itemId, CAST(null as string), pot.itemName, pot.warehouseId, CAST(null as string), pot.unit, pot.quantity,
                        grt.headerCode, grt.quantity
                    )
                    FROM PoHeader poh
                    JOIN PoTransaction pot ON pot.headerId = poh.id AND pot.companyId = poh.companyId
                    LEFT JOIN GrTransaction grt
                        ON grt.refId = pot.id
                       AND grt.companyId = poh.companyId
                    WHERE poh.companyId = :cid
                      AND (
                            LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND poh.orderDate >= COALESCE(:fromDate, poh.orderDate)
                      AND poh.orderDate <= COALESCE(:toDate, poh.orderDate)
                      AND (-1 IN :statuses OR poh.status IN :statuses)
                      AND ('#' IN :types OR poh.type IN :types)
                      AND ('#' IN :vendorCodes OR poh.supplier IN :vendorCodes)
                      AND ('#' IN :currencyCodes OR poh.currency IN :currencyCodes)
                      AND (-1 IN :warehouseIds OR pot.warehouseId IN :warehouseIds)
                      AND (-1 IN :itemIds OR pot.itemId IN :itemIds)
                    ORDER BY poh.orderDate DESC, poh.code ASC, pot.code ASC
                    """,
            countQuery = """
                    SELECT COUNT(pot.id)
                    FROM PoHeader poh
                    JOIN PoTransaction pot ON pot.headerId = poh.id AND pot.companyId = poh.companyId
                    LEFT JOIN GrTransaction grt
                        ON grt.refId = pot.id
                       AND grt.companyId = poh.companyId
                    WHERE poh.companyId = :cid
                      AND (
                            LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND poh.orderDate >= COALESCE(:fromDate, poh.orderDate)
                      AND poh.orderDate <= COALESCE(:toDate, poh.orderDate)
                      AND (-1 IN :statuses OR poh.status IN :statuses)
                      AND ('#' IN :types OR poh.type IN :types)
                      AND ('#' IN :vendorCodes OR poh.supplier IN :vendorCodes)
                      AND ('#' IN :currencyCodes OR poh.currency IN :currencyCodes)
                      AND (-1 IN :warehouseIds OR pot.warehouseId IN :warehouseIds)
                      AND (-1 IN :itemIds OR pot.itemId IN :itemIds)
                    """
    )
    Page<ExecutePurchaseReportRowDTO> searchPurchaseReportRows(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("statuses") Set<Integer> statuses,
            @Param("types") Set<String> types,
            @Param("vendorCodes") Set<String> vendorCodes,
            @Param("currencyCodes") Set<String> currencyCodes,
            @Param("warehouseIds") Set<Long> warehouseIds,
            @Param("itemIds") Set<Long> itemIds,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT NEW com.xdp.po.dto.HistoryOrderReportRowDTO(
                        poh.orderDate, poh.code, poh.type, poh.supplier, poh.currency, poh.exchangeRate, poh.status,
                        pot.itemId, CAST(null as string), pot.itemName, pot.warehouseId, CAST(null as string), pot.unit, pot.quantity, pot.unitCost, pot.totalAmount,
                        pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax, pot.discountPercent, pot.discount, pot.finalUnitCost,
                        pot.refHeaderCode
                    )
                    FROM PoHeader poh
                    JOIN PoTransaction pot ON pot.headerId = poh.id AND pot.companyId = poh.companyId
                    WHERE poh.companyId = :cid
                      AND poh.orderDate >= COALESCE(:fromDate, poh.orderDate)
                      AND poh.orderDate <= COALESCE(:toDate, poh.orderDate)
                      AND ('#' IN :supplierCodes OR poh.supplier IN :supplierCodes)
                      AND ('#' IN :currencies OR poh.currency IN :currencies)
                      AND ('#' IN :types OR poh.type IN :types)
                      AND (-1 IN :statuses OR poh.status IN :statuses)
                      AND (-1 IN :warehouseIds OR pot.warehouseId IN :warehouseIds)
                      AND (-1 IN :itemIds OR pot.itemId IN :itemIds)
                    ORDER BY poh.orderDate DESC , poh.code ASC
                    """,
            countQuery = """
                    SELECT COUNT(pot.id)
                    FROM PoHeader poh
                    JOIN PoTransaction pot ON pot.headerId = poh.id AND pot.companyId = poh.companyId
                    WHERE poh.companyId = :cid
                      AND poh.orderDate >= COALESCE(:fromDate, poh.orderDate)
                      AND poh.orderDate <= COALESCE(:toDate, poh.orderDate)
                      AND ('#' IN :supplierCodes OR poh.supplier IN :supplierCodes)
                      AND ('#' IN :currencies OR poh.currency IN :currencies)
                      AND ('#' IN :types OR poh.type IN :types)
                      AND (-1 IN :statuses OR poh.status IN :statuses)
                      AND (-1 IN :warehouseIds OR pot.warehouseId IN :warehouseIds)
                      AND (-1 IN :itemIds OR pot.itemId IN :itemIds)
                    """
    )
    Page<HistoryOrderReportRowDTO> searchHistoryOrderReportRows(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("supplierCodes") Set<String> supplierCodes,
            @Param("currencies") Set<String> currencies,
            @Param("types") Set<String> types,
            @Param("statuses") Set<Integer> statuses,
            @Param("warehouseIds") Set<Long> warehouseIds,
            @Param("itemIds") Set<Long> itemIds,
            Pageable pageable
    );

    @Query(value = """
            SELECT DISTINCT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, r.usedQuantity, pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, pot.isDiscountItem
            )
            FROM PoTransaction pot
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO' AND ru.targetType = 'REQ-GR'
                  AND ru.companyId = :cid AND ru.status = 1
                GROUP BY ru.sourceTransId
            ) r ON r.sid = pot.id
            WHERE pot.companyId = :cid
              AND pot.headerId = :headerId
              AND pot.status = 1
            """)
    List<PoTransactionDTO> findPoTransactionsForReqGr(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId
    );

    @Query(value = """
            SELECT DISTINCT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode, pot.promiseDate,
                pot.unit, pot.quantity, r.usedQuantity, pot.unitCost,
                pot.discountPercent, pot.discount, pot.finalUnitCost,
                pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status, pot.isDiscountItem
            )
            FROM PoTransaction pot
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO' AND ru.targetType = 'REQ-GR'
                  AND ru.companyId = :cid AND ru.status = 1
                GROUP BY ru.sourceTransId
            ) r ON r.sid = pot.id
            WHERE pot.companyId = :cid
              AND pot.headerId IN :headerIds
              AND pot.status = 1
            """)
    List<PoTransactionDTO> findPoTransactionsForReqGrByHeaderIds(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds
    );

}
