package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.projection.PrTransactionProjection;
import com.xdp.po.model.PrTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PrTransactionRepo extends BaseRepo<PrTransaction, Long> {

    Optional<PrTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<PrTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<PrTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    Stream<PrTransaction> findByCompanyIdAndHeaderId(Long cid, Long headerId);

    void deleteByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                CASE
                    WHEN prUsageSum.totalQty IS NULL OR prUsageSum.totalQty = 0 THEN 'open'
                    WHEN (prt.quantity - prUsageSum.totalQty) = 0 THEN 'close'
                    WHEN (prt.quantity - prUsageSum.totalQty) > 0 THEN 'partial'
                    ELSE 'open'
                END,
                prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                prt.updateBy, prt.version, prt.status
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prh.id = prt.headerId
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                FROM RefUsage ru
                WHERE ru.sourceType = 'PR'
                    AND ru.targetType = 'PO'
                GROUP BY ru.sourceTransId
            ) prUsageSum ON prUsageSum.sid = prt.id
            WHERE prt.companyId = :cid
              AND (prt.headerId IN (:headerIds))
            """)
    Stream<PrTransactionDTO> findByHeaderIds(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                prt.updateBy, prt.version, prt.status
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prh.id = prt.headerId
            WHERE prt.companyId = :cid
              AND (prt.id IN (:ids))
            """)
    Stream<PrTransactionDTO> getByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                CASE
                    WHEN prUsageSum.totalQty IS NULL OR prUsageSum.totalQty = 0 THEN 'open'
                    WHEN (prt.quantity - prUsageSum.totalQty) = 0 THEN 'close'
                    WHEN (prt.quantity - prUsageSum.totalQty) > 0 THEN 'partial'
                    ELSE 'open'
                END,
                prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                prt.updateBy, prt.version, prt.status
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prh.id = prt.headerId
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                FROM RefUsage ru
                WHERE ru.sourceType = 'PR'
                    AND ru.targetType = 'PO'
                GROUP BY ru.sourceTransId
            ) prUsageSum ON prUsageSum.sid = prt.id
            WHERE prt.companyId = :cid
              AND (prt.headerId = :headerId)
            """)
    Stream<PrTransactionDTO> getByHeaderId(@Param("cid") Long cid, @Param("headerId") Long headerId);

    @Query(
            value = """
                    SELECT DISTINCT NEW com.xdp.po.dto.PrTransactionDTO(
                        prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                        prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                        prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                        prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                        prt.updateBy, prt.version, prt.status
                    )
                    FROM PrTransaction prt
                    JOIN PrHeader prh ON prt.headerId = prh.id
                    LEFT JOIN (
                        SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                        FROM RefUsage ru
                        WHERE ru.sourceType = 'PR'
                        GROUP BY ru.sourceTransId
                    ) prUsageSum ON prUsageSum.sid = prt.id
                    WHERE prt.companyId = :cid
                      AND (-1L = :headerId OR prt.headerId = :headerId)
                      AND (-1L = :itemId OR prt.itemId = :itemId)
                      AND (-1L = :siteId OR prt.siteId = :siteId)
                      AND (-1 = :status OR prt.status = :status)
                      AND (:remainingStock = false OR (prt.quantity - COALESCE(prUsageSum.totalQty, 0) > 0))
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT prt.id)
                    FROM PrTransaction prt
                    JOIN PrHeader prh ON prt.headerId = prh.id
                    LEFT JOIN (
                        SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                        FROM RefUsage ru
                        WHERE ru.sourceType = 'PR'
                        GROUP BY ru.sourceTransId
                    ) prUsageSum ON prUsageSum.sid = prt.id
                    WHERE prt.companyId = :cid
                      AND (-1L = :headerId OR prt.headerId = :headerId)
                      AND (-1L = :itemId OR prt.itemId = :itemId)
                      AND (-1L = :siteId OR prt.siteId = :siteId)
                      AND (-1 = :status OR prt.status = :status)
                      AND (:remainingStock = false OR (prt.quantity - COALESCE(prUsageSum.totalQty, 0) > 0))
                    """
    )
    Page<PrTransactionDTO> search(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("status") Integer status,
            @Param("remainingStock") boolean remainingStock,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                prt.updateBy, prt.version, prt.status
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prt.headerId = prh.id
            WHERE prt.companyId = :cid
              AND (-1L = :status OR prh.status = :status)
              AND (
                LOWER(CONCAT(COALESCE(prh.code, ''), COALESCE(prh.name, ''), COALESCE(prt.itemName, '')))
                LIKE CONCAT('%', LOWER(:keyword), '%')
                OR :keyword = '#'
              )
              AND (:type = '#' OR prh.type = :type)
              AND (:itemId = -1L OR prt.itemId = :itemId)
              AND (:siteId = -1L OR prt.siteId = :siteId)
              AND (prh.requestDate >= COALESCE(:fromRequestDate, prh.requestDate))
              AND (prh.requestDate <= COALESCE(:toRequestDate, prh.requestDate))
              AND (prh.promiseDate >= COALESCE(:fromPromiseDate, prh.promiseDate))
              AND (prh.promiseDate <= COALESCE(:toPromiseDate, prh.promiseDate))
            """)
    Page<PrTransactionDTO> searchBy(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("type") String type,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("fromRequestDate") Date fromRequestDate,
            @Param("toRequestDate") Date toRequestDate,
            @Param("fromPromiseDate") Date fromPromiseDate,
            @Param("toPromiseDate") Date toPromiseDate,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query(
            value = """
                    WITH 
                    /* === 1) Lấy danh sách PR liên quan === */
                    base_pr AS MATERIALIZED (
                        SELECT id
                        FROM {h-schema}pr_transaction prt
                        WHERE prt.company_id = :cid
                          AND (prt.header_id IN :headerIds)
                          AND (prt.status = 1)
                    ),

                    /* === 2) Tổng quantity của PR === */
                    pr_total AS MATERIALIZED (
                        SELECT 
                            prt.id AS ref_id,
                            SUM(prt.quantity) AS total_quantity
                        FROM {h-schema}pr_transaction prt
                        WHERE prt.id IN (SELECT id FROM base_pr)
                        GROUP BY prt.id
                    ),

                    /* === 3) Tổng draft PO status=5 theo ref PR === */
                    draft_total AS MATERIALIZED (
                        SELECT 
                            pot.ref_id AS ref_id,
                            SUM(pot.quantity) AS total_draft
                        FROM {h-schema}po_transaction pot
                        JOIN {h-schema}po_header poh 
                            ON poh.id = pot.header_id
                        WHERE poh.status = 5
                          AND pot.ref_id IN (SELECT id FROM base_pr)
                        GROUP BY pot.ref_id
                    ),

                    /* === 4) Draft thuộc PO khác === */
                    draft_other AS MATERIALIZED (
                        SELECT 
                            pot.ref_id AS ref_id,
                            SUM(pot.quantity) AS other_draft
                        FROM {h-schema}po_transaction pot
                        JOIN {h-schema}po_header poh 
                            ON poh.id = pot.header_id
                        WHERE poh.status = 5
                          AND pot.ref_id IN (SELECT id FROM base_pr)
                        GROUP BY pot.ref_id
                    ),

                    /* === 5) Tổng usage PR → PO === */
                    used_total AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS total_used
                        FROM {h-schema}ref_usage ru
                        WHERE ru.source_type = 'PR'
                          AND ru.target_type = 'PO'
                          AND ru.source_trans_id IN (SELECT id FROM base_pr)
                        GROUP BY ru.source_trans_id
                    ),

                    /* === 6) Usage thuộc PO khác === */
                    used_other AS MATERIALIZED (
                        SELECT 
                            ru.source_trans_id AS ref_id,
                            SUM(ru.quantity) AS other_used
                        FROM {h-schema}ref_usage ru
                        WHERE ru.source_type = 'PR'
                          AND ru.target_type = 'PO'
                          AND ru.source_trans_id IN (SELECT id FROM base_pr)
                        GROUP BY ru.source_trans_id
                    )

                    SELECT 
                        prt.id AS id,
                        prt.code AS code,
                        prt.header_id AS headerId,
                        prt.header_code AS headerCode,

                        prt.item_id AS itemId,
                        prt.item_code AS itemCode,
                        prt.item_name AS itemName,
                              
                        prt.site_id AS siteId,
                        prt.warehouse_id AS warehouseId,
                        prh.org_id AS orgId,
                              
                        prt.unit AS unit,
                        prt.quantity AS quantity,
                        prt.unit_cost AS unitCost,
                        prt.total_amount AS totalAmount,
                        prt.promise_date AS promiseDate,
                        prt.description AS description,
                              
                        prt.company_id AS companyId,
                        prt.create_date AS createDate,
                        prt.create_by AS createBy,
                        prt.modified_date AS modifiedDate,
                        prt.update_by AS updateBy,
                        prt.version AS version,
                        prt.status AS status,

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

                    FROM {h-schema}pr_transaction prt
                    INNER JOIN {h-schema}pr_header prh ON prh.id = prt.header_id
                    LEFT JOIN pr_total p_t ON p_t.ref_id = prt.id
                    LEFT JOIN draft_total d_t ON d_t.ref_id = prt.id
                    LEFT JOIN draft_other d_o ON d_o.ref_id = prt.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = prt.id
                    LEFT JOIN used_other u_o ON u_o.ref_id = prt.id

                    WHERE prt.company_id = :cid
                      AND (prt.header_id IN :headerIds)
                      AND (prt.status = 1)
                      AND (
                            :remainingStock = FALSE OR
                            (COALESCE(p_t.total_quantity, 0)
                            - COALESCE(d_t.total_draft, 0)
                            - COALESCE(u_t.total_used, 0)) > 0
                      )
                    ORDER BY prt.id
                    """,
            nativeQuery = true
    )
    Stream<PrTransactionProjection> getListDataByHeaderIds(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds,
            @Param("remainingStock") boolean remainingStock
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                prt.updateBy, prt.version, prt.status
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prt.headerId = prh.id
            WHERE prt.companyId = :cid
              AND (prt.headerId = :headerId)
              AND (-1 IN :ignoreIds OR prt.id NOT IN :ignoreIds)
            """)
    Stream<PrTransactionDTO> getPrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
                SELECT DISTINCT NEW com.xdp.po.dto.PrTransactionDTO(
                    prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                    prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                    prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                    prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                    prt.updateBy, prt.version, prt.status
                )
                FROM PrTransaction prt
                JOIN PrHeader prh ON prt.headerId = prh.id
                LEFT JOIN (
                    SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                    FROM RefUsage ru
                    WHERE ru.sourceType = 'PR'
                    GROUP BY ru.sourceTransId
                ) prUsageSum ON prUsageSum.sid = prt.id
                WHERE prt.companyId = :cid
                  AND prt.headerId IN :headerIds
                  AND (:remainingStock = false OR (prt.quantity - COALESCE(prUsageSum.totalQty, 0) > 0))
            """)
    Stream<PrTransactionDTO> getPrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds,
            @Param("remainingStock") boolean remainingStock
    );

    @Query("""
            SELECT prt
            FROM PrTransaction prt
            WHERE prt.companyId = :cid
              AND (prt.headerId = :headerId)
              AND (-1 IN :ignoreIds OR prt.id NOT IN :ignoreIds)
            """)
    Stream<PrTransaction> getPrTransactionBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    /*@Query("""
            SELECT prt
            FROM PrTransaction prt
            WHERE prt.companyId = :cid
              AND (prt.id IN :ids)
              AND (-1 IN :ignoreIds OR prt.id NOT IN :ignoreIds)
            """)
    Stream<PrTransaction> getPrTransactionBy(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids,
            @Param("ignoreIds") Set<Long> ignoreIds
    );*/

}
