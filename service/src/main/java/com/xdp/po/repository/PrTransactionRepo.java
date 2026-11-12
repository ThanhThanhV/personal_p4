package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.projection.PrTransactionProjection;
import com.xdp.po.model.PrTransaction;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PrTransactionRepo extends BaseRepo<PrTransaction, Long> {

    /**
     * Dong PR con mo theo item (MRP): PR khong o trang thai trong :closedStatuses, chua dong (requestStatus != close),
     * con SL chua dat. SL da dat = tong SL dong PO DA DUYET (poh.status = 1) tham chieu dong PR (refId + refHeaderCode).
     */
    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO(
                prt.id, prh.code, prt.itemId, null, prt.siteId, null, prt.warehouseId, null, prt.unit,
                COALESCE(prt.promiseDate, prh.promiseDate, prh.dueDate, prh.requestDate),
                prt.quantity, COALESCE(o.orderedQty, 0), (prt.quantity - COALESCE(o.orderedQty, 0))
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prt.headerId = prh.id AND prh.companyId = prt.companyId
            LEFT JOIN (
                SELECT pot.refId AS rid, pot.refHeaderCode AS rcode, SUM(pot.quantity) AS orderedQty
                FROM PoTransaction pot
                JOIN PoHeader poh ON pot.headerId = poh.id
                WHERE pot.companyId = :cid AND poh.status = 1 AND pot.refId IS NOT NULL
                GROUP BY pot.refId, pot.refHeaderCode
            ) o ON o.rid = prt.id AND o.rcode = prh.code
            WHERE prt.companyId = :cid
              AND prt.itemId IN :itemIds
              AND prh.status NOT IN :closedStatuses
              AND (prh.requestStatus IS NULL OR prh.requestStatus <> 'close')
              AND (prt.quantity - COALESCE(o.orderedQty, 0)) > 0
            ORDER BY prt.itemId, prh.code
            """)
    Stream<com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO> findOpenRequisitionByItemIds(
            @Param("cid") Long cid,
            @Param("itemIds") Set<Long> itemIds,
            @Param("closedStatuses") Set<Integer> closedStatuses
    );

    Optional<PrTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<PrTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<PrTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    Stream<PrTransaction> findByCompanyIdAndHeaderId(Long cid, Long headerId);

    void deleteByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                CASE
                    WHEN prUsageSum.totalAmt IS NULL OR prUsageSum.totalAmt = 0 THEN 'open'
                    WHEN (prt.totalAmount - prUsageSum.totalAmt) <= 0 THEN 'close'
                    WHEN (prt.totalAmount - prUsageSum.totalAmt) > 0 THEN 'partial'
                    ELSE 'open'
                END,
                prt.data,
                prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                prt.updateBy, prt.version, prt.status
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prh.id = prt.headerId
            LEFT JOIN (
                /* Da chuyen tu quantity (ref_usage PR-PO) sang amount (po_pr_amount_usage). Logic cu:
                   SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                   FROM RefUsage ru WHERE ru.sourceType = 'PR' AND ru.targetType = 'PO'
                   GROUP BY ru.sourceTransId */
                SELECT u.prDetailId AS sid, SUM(u.amount) AS totalAmt
                FROM PoPrAmountUsage u
                WHERE u.status = 1
                GROUP BY u.prDetailId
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
                prt.itemId, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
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
                prt.itemId, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.promiseDate, prt.description,
                CASE
                    WHEN prUsageSum.totalAmt IS NULL OR prUsageSum.totalAmt = 0 THEN 'open'
                    WHEN (prt.totalAmount - prUsageSum.totalAmt) <= 0 THEN 'close'
                    WHEN (prt.totalAmount - prUsageSum.totalAmt) > 0 THEN 'partial'
                    ELSE 'open'
                END,
                prt.data,
                prt.companyId, prt.createDate, prt.createBy, prt.modifiedDate,
                prt.updateBy, prt.version, prt.status
            )
            FROM PrTransaction prt
            JOIN PrHeader prh ON prh.id = prt.headerId
            LEFT JOIN (
                /* Da chuyen tu quantity (ref_usage PR-PO) sang amount (po_pr_amount_usage). Logic cu:
                   SELECT ru.sourceTransId AS sid, SUM(ru.quantity) AS totalQty
                   FROM RefUsage ru WHERE ru.sourceType = 'PR' AND ru.targetType = 'PO'
                   GROUP BY ru.sourceTransId */
                SELECT u.prDetailId AS sid, SUM(u.amount) AS totalAmt
                FROM PoPrAmountUsage u
                WHERE u.status = 1
                GROUP BY u.prDetailId
            ) prUsageSum ON prUsageSum.sid = prt.id
            WHERE prt.companyId = :cid
              AND (prt.headerId = :headerId)
            """)
    Stream<PrTransactionDTO> getByHeaderId(@Param("cid") Long cid, @Param("headerId") Long headerId);

    @Query(
            value = """
                    SELECT DISTINCT NEW com.xdp.po.dto.PrTransactionDTO(
                        prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                        prt.itemId, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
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
                      AND (-1L = :warehouseId OR prt.warehouseId = :warehouseId)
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
                      AND (-1L = :warehouseId OR prt.warehouseId = :warehouseId)
                      AND (-1 = :status OR prt.status = :status)
                      AND (:remainingStock = false OR (prt.quantity - COALESCE(prUsageSum.totalQty, 0) > 0))
                    """
    )
    Page<PrTransactionDTO> search(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("status") Integer status,
            @Param("remainingStock") boolean remainingStock,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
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
            @Param("fromRequestDate") Instant fromRequestDate,
            @Param("toRequestDate") Instant toRequestDate,
            @Param("fromPromiseDate") Instant fromPromiseDate,
            @Param("toPromiseDate") Instant toPromiseDate,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query(
            value = """
                    WITH
                    /* 1. Lay danh sach PR lien quan === */
                    base_pr AS (
                        SELECT id
                        FROM {h-schema}pr_transaction prt
                        WHERE prt.company_id = :cid
                          AND (prt.header_id IN :headerIds)
                          AND (prt.status = 1)
                    ),

                    /* 2. Tong quantity/amount cua PR === */
                    pr_total AS (
                        SELECT
                            prt.id AS ref_id,
                            SUM(prt.quantity) AS total_quantity,
                            SUM(prt.total_amount) AS total_amount
                        FROM {h-schema}pr_transaction prt
                        WHERE prt.id IN (SELECT id FROM base_pr)
                        GROUP BY prt.id
                    ),

                    /* 3. Tong da dung (PR -> PO), nguon tu po_pr_amount_usage (ke ca PO nhap) ===
                       Thay the ref_usage (source_type='PR', target_type='PO' - chi ghi khi PO trinh
                       duyet), vi po_pr_amount_usage ghi ngay khi PO line duoc luu. */
                    used_total AS (
                        SELECT
                            u.pr_detail_id AS ref_id,
                            SUM(u.quantity) AS total_used,
                            SUM(u.amount) AS total_used_amount
                        FROM {h-schema}po_pr_amount_usage u
                        WHERE u.status = 1
                          AND u.pr_detail_id IN (SELECT id FROM base_pr)
                        GROUP BY u.pr_detail_id
                    )

                    SELECT
                        prt.id AS id,
                        prt.code AS code,
                        prt.header_id AS headerId,
                        prt.header_code AS headerCode,

                        prt.item_id AS itemId,
                        prt.item_name AS itemName,
                        CAST(null AS text) AS itemCode,

                        prt.site_id AS siteId,
                        CAST(null AS text) AS siteCode,
                        prt.warehouse_id AS warehouseId,
                        CAST(null AS text) AS warehouseCode,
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

                        /* Remaining Info theo SO LUONG - nguon tu po_pr_amount_usage.quantity thay vi
                           ref_usage.quantity (xem CTE used_total) */
                        COALESCE(p_t.total_quantity, 0) AS totalQuantity,
                        COALESCE(u_t.total_used, 0) AS usedQuantity,
                        COALESCE(p_t.total_quantity, 0) - COALESCE(u_t.total_used, 0) AS remainingQuantity,

                        /* Remaining Info theo GIA TRI - dung de loc "con hang"/hien thi thay quantity */
                        COALESCE(p_t.total_amount, 0) AS totalAmountRef,
                        COALESCE(u_t.total_used_amount, 0) AS usedAmountRef,
                        COALESCE(p_t.total_amount, 0) - COALESCE(u_t.total_used_amount, 0) AS remainingAmountRef

                    FROM {h-schema}pr_transaction prt
                    INNER JOIN {h-schema}pr_header prh ON prh.id = prt.header_id
                    LEFT JOIN pr_total p_t ON p_t.ref_id = prt.id
                    LEFT JOIN used_total u_t ON u_t.ref_id = prt.id
                    WHERE prt.company_id = :cid
                      AND (prt.header_id IN :headerIds)
                      AND (prt.status = 1)
                      AND (
                            :remainingStock = FALSE OR
                            (COALESCE(p_t.total_amount, 0)
                            - COALESCE(u_t.total_used_amount, 0)) > 0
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
                prt.itemId, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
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
                    prt.itemId, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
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

    List<PrTransaction> findByHeaderCodeIn(List<String> headerCodes);

    List<PrTransaction> findByCompanyIdAndHeaderCodeIn(Long companyId, Set<String> headerCodes);

    @Query("""
            SELECT pt
            FROM PrTransaction pt
            WHERE pt.companyId = :cid
              AND pt.headerCode IN :headerCodes
              AND (-1 IN :itemIds OR pt.itemId IN :itemIds)
              AND (-1 IN :warehouseIds OR pt.warehouseId IN :warehouseIds)
            """)
    List<PrTransaction> searchForPurchaseRequisitionReport(
            @Param("cid") Long cid,
            @Param("headerCodes") Set<String> headerCodes,
            @Param("itemIds") Set<Long> itemIds,
            @Param("warehouseIds") Set<Long> warehouseIds
    );


    @Query("""
            SELECT prh.code
            FROM PrHeader prh
            JOIN PrTransaction prt ON prt.headerId = prh.id
            WHERE prh.companyId = :cid
              AND prh.code IN :sourceCodes
              AND prh.status = 1
              AND prt.status = 1
              AND prt.id NOT IN :sourceTransIds
            GROUP BY prh.code
            """)
    Set<String> findPrHeaderCodesHasTransactionNotUsed(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes,
            @Param("sourceTransIds") Set<Long> sourceTransIds
    );

    @Modifying
    @Transactional
    @Query("""
                UPDATE PrTransaction t
                SET t.status = :status
                WHERE t.companyId = :companyId
                   AND t.headerId = :headerId
            """)
    int updateStatus(
            @Param("companyId") Long companyId,
            @Param("headerId") Long headerId,
            @Param("status") Integer status
    );

}
