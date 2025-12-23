package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.model.PoTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PoTransactionRepo extends BaseRepo<PoTransaction, Long> {

    @Query(
            value = """
                        SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                            pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                            pot.itemId, pot.itemCode, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                            pot.unit, pot.quantity, pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount,
                            pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                            pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                            pot.updateBy, pot.version, pot.status,
                            NEW com.xdp.po.dto.RemainingInfoDTO(
                                pot.quantity,
                                COALESCE(g.draftQuantity, 0),
                                COALESCE(r.usedQuantity, 0)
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
                            GROUP BY grt.refId
                        ) g ON g.pid = pot.id
                        LEFT JOIN (
                            SELECT ru.sourceTransId AS pid,
                                   SUM(ru.quantity) AS usedQuantity
                            FROM RefUsage ru
                            WHERE ru.sourceType = 'PO' AND ru.targetType = 'GR'
                            GROUP BY ru.sourceTransId
                        ) r ON r.pid = pot.id
                        WHERE pot.companyId = :cid
                          AND pot.headerId = :headerId
                          AND (:itemId = -1L OR pot.itemId = :itemId)
                          AND (:siteId = -1L OR pot.siteId = :siteId)
                          AND (:warehouseId = -1L OR pot.warehouseId = :warehouseId)
                          AND (:status = -1 OR pot.status = :status)
                          AND (
                              :remainingStock = FALSE OR
                              (pot.quantity - COALESCE(g.draftQuantity, 0) - COALESCE(r.usedQuantity, 0)) > 0
                          )
                        ORDER BY pot.id
                    """)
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

    @Query(
            value = """
                    WITH 
                    /* === 1) Lấy danh sách PO liên quan === */
                    base_po AS MATERIALIZED (
                        SELECT id
                        FROM scm_po_service.po_transaction pot
                        WHERE pot.company_id = :cid
                          AND pot.header_id = :headerId
                          AND (:itemId = -1 OR pot.item_id = :itemId)
                          AND (:siteId = -1 OR pot.site_id = :siteId)
                          AND (:warehouseId = -1 OR pot.warehouse_id = :warehouseId)
                          AND (:status = -1 OR pot.status = :status)
                    ),

                    /* === 2) Tổng quantity của PO === */
                    po_total AS MATERIALIZED (
                        SELECT 
                            pot.id AS ref_id,
                            SUM(pot.quantity) AS total_quantity
                        FROM scm_po_service.po_transaction pot
                        WHERE pot.id IN (SELECT id FROM base_po)
                        GROUP BY pot.id
                    ),

                    /* === 3) Tổng draft GR status=5 theo ref PO === */
                    draft_total AS MATERIALIZED (
                        SELECT 
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS total_draft
                        FROM scm_po_service.gr_transaction grt
                        JOIN scm_po_service.gr_header grh 
                            ON grh.id = grt.header_id
                        WHERE grh.status = 5
                          AND grt.ref_id IN (SELECT id FROM base_po)
                        GROUP BY grt.ref_id
                    ),

                    /* === 4) Draft thuộc GR khác === */
                    draft_other AS MATERIALIZED (
                        SELECT 
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS other_draft
                        FROM scm_po_service.gr_transaction grt
                        JOIN scm_po_service.gr_header grh 
                            ON grh.id = grt.header_id
                        WHERE grh.status = 5
                          AND grt.ref_id IN (SELECT id FROM base_po)
                          AND grt.header_id <> :headerId
                        GROUP BY grt.ref_id
                    ),

                    /* === 5) Tổng usage PO → GR === */
                    used_total AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS total_used
                        FROM scm_po_service.ref_usage ru
                        WHERE ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.source_trans_id IN (SELECT id FROM base_po)
                        GROUP BY ru.source_trans_id
                    ),

                    /* === 6) Usage thuộc GR khác === */
                    used_other AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS other_used
                        FROM scm_po_service.ref_usage ru
                        WHERE ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.source_trans_id IN (SELECT id FROM base_po)
                          AND ru.target_trans_id NOT IN (
                              SELECT id FROM scm_po_service.gr_transaction
                              WHERE header_id = :headerId
                          )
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
                        pot.item_code AS itemCode,
                        pot.item_name AS itemName,
                              
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                              
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.unit_cost AS unitCost,
                              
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

                    FROM scm_po_service.po_transaction pot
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
            countQuery = """
                    SELECT COUNT(*)
                    FROM scm_po_service.po_transaction pot
                    WHERE pot.company_id = :cid
                      AND pot.header_id = :headerId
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
                pot.itemId, pot.itemCode, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                pot.unit, pot.quantity, pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            LEFT JOIN PrTransaction prt ON prt.id = pot.refId
            INNER JOIN PrHeader prh ON prh.id = prt.headerId
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO'
                GROUP BY ru.sourceTransId
            ) poUsageSum ON poUsageSum.sid = pot.id
            WHERE pot.companyId = :cid
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND ('#' IN :prHeaderCodes OR prh.code IN :prHeaderCodes)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
              AND (poh.orderDate >= COALESCE(:fromOrderDate, poh.orderDate))
              AND (poh.orderDate <= COALESCE(:toOrderDate, poh.orderDate))
              AND (:remainingStock = false OR (pot.quantity - COALESCE(poUsageSum.totalQty, 0) > 0))
              AND (-1 = :status OR poh.status = :status)
            """)
    Stream<PoTransactionDTO> getListBy(
            @Param("cid") Long cid,
            @Param("supplier") String supplier,
            @Param("prHeaderCodes") Set<String> prHeaderCodes,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            @Param("fromOrderDate") Date fromOrderDate,
            @Param("toOrderDate") Date toOrderDate,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoTransactionDTO(
                pot.id, pot.code, poh.id, poh.code, pot.refId, pot.refCode, pot.refHeaderCode,
                pot.itemId, pot.itemCode, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                pot.unit, pot.quantity, pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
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
                        /* 1) Lấy toàn bộ ref_id của header hiện tại */
                        base_ref AS MATERIALIZED (
                            SELECT DISTINCT ref_id
                            FROM scm_po_service.po_transaction
                            WHERE company_id = :cid
                              AND header_id = :headerId
                        ),

                        /* 2) Tổng draft tất cả PO status=5 CHỈ ref liên quan */
                        draft_total AS MATERIALIZED (
                            SELECT 
                                pot.ref_id,
                                SUM(pot.quantity) AS total_draft
                            FROM scm_po_service.po_transaction pot
                            JOIN scm_po_service.po_header poh 
                                ON poh.id = pot.header_id
                            WHERE poh.status = 5
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_ref br
                                    WHERE br.ref_id = pot.ref_id
                                )
                            GROUP BY pot.ref_id
                        ),

                        /* 3) Draft của chính PO hiện tại */
                        draft_this AS MATERIALIZED (
                            SELECT 
                                pot.ref_id,
                                pot.header_id,
                                SUM(pot.quantity) AS draft_qty
                            FROM scm_po_service.po_transaction pot
                            JOIN scm_po_service.po_header poh 
                                ON poh.id = pot.header_id
                            WHERE poh.status = 5
                              AND pot.header_id = :headerId
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_ref br
                                    WHERE br.ref_id = pot.ref_id
                                )
                            GROUP BY pot.ref_id, pot.header_id
                        ),

                        /* 4) Tổng USED của PR → PO CHỈ ref liên quan */
                        used_total AS MATERIALIZED (
                            SELECT 
                                ru.source_trans_id AS ref_id,
                                SUM(ru.quantity) AS total_used
                            FROM scm_po_service.ref_usage ru
                            WHERE ru.source_type = 'PR'
                              AND ru.target_type = 'PO'
                              AND EXISTS (
                                    SELECT 1 
                                    FROM base_ref br 
                                    WHERE br.ref_id = ru.source_trans_id
                                )
                            GROUP BY ru.source_trans_id
                        ),

                        /* 5) USED thuộc đúng PO này */
                        used_this AS MATERIALIZED (
                            SELECT 
                                ru.source_trans_id AS ref_id,
                                ru.target_trans_id AS pot_id,
                                SUM(ru.quantity) AS used_qty
                            FROM scm_po_service.ref_usage ru
                            WHERE ru.source_type = 'PR'
                              AND ru.target_type = 'PO'
                              AND EXISTS (
                                    SELECT 1 
                                    FROM base_ref br 
                                    WHERE br.ref_id = ru.source_trans_id
                                )
                            GROUP BY ru.source_trans_id, ru.target_trans_id
                        ),

                        /* 6) Tổng PR Quantity CHỈ ref liên quan */
                        pr_total AS MATERIALIZED (
                            SELECT 
                                prt.id AS ref_id,
                                SUM(prt.quantity) AS total_quantity
                            FROM scm_po_service.pr_transaction prt
                            WHERE EXISTS (
                                    SELECT 1
                                    FROM base_ref br
                                    WHERE br.ref_id = prt.id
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
                        pot.item_code AS itemCode,
                        pot.item_name AS itemName,
                              
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                              
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.unit_cost AS unitCost,
                              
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

                        /* ---- Remaining Info ---- */

                        /* Tổng quantity của PR */
                        COALESCE(pr.total_quantity, 0) AS totalQuantity,

                        /* Draft tổng của các PO khác */
                        COALESCE(dt.total_draft, 0) AS draftQuantity,

                        /* Used tổng */
                        COALESCE(ut.total_used, 0) AS usedQuantity,

                        /* Draft other */
                        GREATEST(
                            COALESCE(dt.total_draft, 0) 
                            - COALESCE(dh.draft_qty, 0),
                            0
                        ) AS otherDraftQuantity,

                        /* Used other */
                        GREATEST(
                            COALESCE(ut.total_used, 0) 
                            - COALESCE(uh.used_qty, 0),
                            0
                        ) AS otherUsedQuantity

                    FROM scm_po_service.po_transaction pot
                    LEFT JOIN pr_total pr 
                        ON pr.ref_id = pot.ref_id
                    LEFT JOIN draft_total dt 
                        ON dt.ref_id = pot.ref_id
                    LEFT JOIN draft_this dh 
                        ON dh.ref_id = pot.ref_id 
                       AND dh.header_id = pot.header_id
                    LEFT JOIN used_total ut 
                        ON ut.ref_id = pot.ref_id
                    LEFT JOIN used_this uh 
                        ON uh.ref_id = pot.ref_id
                       AND uh.pot_id = pot.id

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
                pot.itemId, pot.itemCode, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                pot.unit, pot.quantity, pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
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

    Stream<PoTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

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
                    /* === 1) Lấy danh sách PO liên quan === */
                    base_po AS MATERIALIZED (
                        SELECT id
                        FROM scm_po_service.po_transaction pot
                        WHERE pot.company_id = :cid
                          AND (-1 = :siteId OR pot.site_id = :siteId)
                          AND (pot.header_id IN :headerIds)
                          AND (pot.status = 1)
                    ),

                    /* === 2) Tổng quantity của PO === */
                    po_total AS MATERIALIZED (
                        SELECT 
                            pot.id AS ref_id,
                            SUM(pot.quantity) AS total_quantity
                        FROM scm_po_service.po_transaction pot
                        WHERE pot.id IN (SELECT id FROM base_po)
                        GROUP BY pot.id
                    ),

                    /* === 3) Tổng draft GR status=5 theo ref PO === */
                    draft_total AS MATERIALIZED (
                        SELECT 
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS total_draft
                        FROM scm_po_service.gr_transaction grt
                        JOIN scm_po_service.gr_header grh 
                            ON grh.id = grt.header_id
                        WHERE grh.status = 5
                          AND grt.ref_id IN (SELECT id FROM base_po)
                        GROUP BY grt.ref_id
                    ),

                    /* === 4) Draft thuộc GR khác === */
                    draft_other AS MATERIALIZED (
                        SELECT 
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS other_draft
                        FROM scm_po_service.gr_transaction grt
                        JOIN scm_po_service.gr_header grh 
                            ON grh.id = grt.header_id
                        WHERE grh.status = 5
                          AND grt.ref_id IN (SELECT id FROM base_po)
                        GROUP BY grt.ref_id
                    ),

                    /* === 5) Tổng usage PO → GR === */
                    used_total AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS total_used
                        FROM scm_po_service.ref_usage ru
                        WHERE ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.source_trans_id IN (SELECT id FROM base_po)
                        GROUP BY ru.source_trans_id
                    ),

                    /* === 6) Usage thuộc GR khác === */
                    used_other AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS other_used
                        FROM scm_po_service.ref_usage ru
                        WHERE ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.source_trans_id IN (SELECT id FROM base_po)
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
                        pot.item_code AS itemCode,
                        pot.item_name AS itemName,
                              
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                              
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.unit_cost AS unitCost,
                              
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

                    FROM scm_po_service.po_transaction pot
                    LEFT JOIN po_total p_t ON p_t.ref_id = pot.id
                    LEFT JOIN draft_total d_t ON d_t.ref_id = pot.id
                    LEFT JOIN draft_other d_o ON d_o.ref_id = pot.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = pot.id
                    LEFT JOIN used_other u_o ON u_o.ref_id = pot.id

                    WHERE pot.company_id = :cid
                      AND (-1 = :siteId OR pot.site_id = :siteId)
                      AND (pot.header_id IN :headerIds)
                      AND (pot.status = 1)
                      AND (
                            :remainingStock = FALSE OR
                            (COALESCE(p_t.total_quantity, 0)
                            - COALESCE(d_t.total_draft, 0)
                            - COALESCE(u_t.total_used, 0)) > 0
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
                    /* === 1) Lấy danh sách PO liên quan === */
                    base_po AS MATERIALIZED (
                        SELECT id
                        FROM scm_po_service.po_transaction pot
                        WHERE pot.company_id = :cid
                          AND (-1 = :siteId OR pot.site_id = :siteId)
                          AND (-1 IN :transactionIds OR pot.id IN :transactionIds)
                          AND (pot.status = 1)
                    ),

                    /* === 2) Tổng quantity của PO === */
                    po_total AS MATERIALIZED (
                        SELECT 
                            pot.id AS ref_id,
                            SUM(pot.quantity) AS total_quantity
                        FROM scm_po_service.po_transaction pot
                        WHERE pot.id IN (SELECT id FROM base_po)
                        GROUP BY pot.id
                    ),

                    /* === 3) Tổng draft GR status=5 theo ref PO === */
                    draft_total AS MATERIALIZED (
                        SELECT 
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS total_draft
                        FROM scm_po_service.gr_transaction grt
                        JOIN scm_po_service.gr_header grh 
                            ON grh.id = grt.header_id
                        WHERE grh.status = 5
                          AND grt.ref_id IN (SELECT id FROM base_po)
                        GROUP BY grt.ref_id
                    ),

                    /* === 4) Draft thuộc GR khác === */
                    draft_other AS MATERIALIZED (
                        SELECT 
                            grt.ref_id AS ref_id,
                            SUM(grt.quantity) AS other_draft
                        FROM scm_po_service.gr_transaction grt
                        JOIN scm_po_service.gr_header grh 
                            ON grh.id = grt.header_id
                        WHERE grh.status = 5
                          AND grt.ref_id IN (SELECT id FROM base_po)
                        GROUP BY grt.ref_id
                    ),

                    /* === 5) Tổng usage PO → GR === */
                    used_total AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS total_used
                        FROM scm_po_service.ref_usage ru
                        WHERE ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.source_trans_id IN (SELECT id FROM base_po)
                        GROUP BY ru.source_trans_id
                    ),

                    /* === 6) Usage thuộc GR khác === */
                    used_other AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS other_used
                        FROM scm_po_service.ref_usage ru
                        WHERE ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.source_trans_id IN (SELECT id FROM base_po)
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
                        pot.item_code AS itemCode,
                        pot.item_name AS itemName,
                              
                        pot.site_id AS siteId,
                        pot.warehouse_id AS warehouseId,
                        pot.org_id AS orgId,
                        pot.org_code AS orgCode,
                              
                        pot.unit AS unit,
                        pot.quantity AS quantity,
                        pot.unit_cost AS unitCost,
                              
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

                    FROM scm_po_service.po_transaction pot
                    LEFT JOIN po_total p_t ON p_t.ref_id = pot.id
                    LEFT JOIN draft_total d_t ON d_t.ref_id = pot.id
                    LEFT JOIN draft_other d_o ON d_o.ref_id = pot.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = pot.id
                    LEFT JOIN used_other u_o ON u_o.ref_id = pot.id

                    WHERE pot.company_id = :cid
                      AND (-1 = :siteId OR pot.site_id = :siteId)
                      AND (-1 IN :transactionIds OR pot.id IN :transactionIds)
                      AND (pot.status = 1)
                      AND (
                            :remainingStock = FALSE OR
                            (COALESCE(p_t.total_quantity, 0)
                            - COALESCE(d_t.total_draft, 0)
                            - COALESCE(u_t.total_used, 0)) > 0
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
                pot.itemId, pot.itemCode, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                pot.unit, pot.quantity, pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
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
                pot.itemId, pot.itemCode, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                pot.unit, pot.quantity, pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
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
                pot.itemId, pot.itemCode, pot.itemName, pot.siteId, pot.warehouseId, pot.orgId, pot.orgCode,
                pot.unit, pot.quantity, pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount,
                pot.totalAmountAfterTax, pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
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

}
