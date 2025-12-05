package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PoTransactionDTO;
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

    @Query("""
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
              AND (-1 = :siteId OR pot.siteId = :siteId)
              AND (pot.headerId IN :headerIds)
              AND (pot.status = 1)
              AND (
                  :remainingStock = FALSE OR
                  (pot.quantity - COALESCE(g.draftQuantity, 0) - COALESCE(r.usedQuantity, 0)) > 0
              )
            """)
    Stream<PoTransactionDTO> getListDataByHeaderIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("headerIds") Set<Long> headerIds,
            @Param("remainingStock") boolean remainingStock
    );

    @Query("""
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
              AND (-1 = :siteId OR pot.siteId = :siteId)
              AND (-1 IN :transactionIds OR pot.id IN :transactionIds)
              AND (pot.status = 1)
              AND (
                  :remainingStock = FALSE OR
                  (pot.quantity - COALESCE(g.draftQuantity, 0) - COALESCE(r.usedQuantity, 0)) > 0
              )
            """)
    Stream<PoTransactionDTO> getListDataByTransactionIds(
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
