package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PrTransactionDTO;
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

    @Query("SELECT prt FROM PrTransaction prt WHERE prt.companyId = :cid AND prt.headerId IN :headerIds")
    List<PrTransaction> findByHeaderIds(@Param("cid") Long cid, @Param("headerIds") Set<Long> headerIds);

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.description,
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
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.description,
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
                        prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.description,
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
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.description,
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

    @Query("""
            SELECT NEW com.xdp.po.dto.PrTransactionDTO(
                prt.id, prt.code, prt.headerId, prt.headerCode, prh.type, prh.transType, prt.siteId, prt.warehouseId,
                prt.itemId, prt.itemCode, prt.itemName, prh.orgId, prt.unit, prt.unitBase,
                prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.description,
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
                    prt.unitCost, prt.quantity, prt.totalAmount, prt.baseAmount, prt.description,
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
