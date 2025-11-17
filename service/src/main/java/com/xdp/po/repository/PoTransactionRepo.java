package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.PoTransaction;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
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

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :companyId
              AND (pot.poHeaderId = :poHeaderId)
              AND (:itemId = -1L OR pot.itemId = :itemId)
              AND (:siteId = -1L OR pot.siteId = :siteId)
              AND (:warehouseId = -1L OR pot.warehouseId = :warehouseId)
              AND (:remainingStock = false OR (pot.quantity - COALESCE(pot.grQuantityReceived, 0) > 0))
              AND (:status = -1 OR pot.status = :status)
            """)
    Page<PoTransactionDTO> search(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            INNER JOIN PoHeader poh ON poh.id = pot.poHeaderId
            LEFT JOIN PrTransaction prt ON prt.id = pot.refId
            INNER JOIN PrHeader prh ON prh.id = prt.prHeaderId
            WHERE pot.companyId = :cid
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND ('#' IN :prHeaderCodes OR prh.code IN :prHeaderCodes)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
              AND (poh.orderDate >= COALESCE(:fromOrderDate, poh.orderDate))
              AND (poh.orderDate <= COALESCE(:toOrderDate, poh.orderDate))
              AND (:remainingStock = false OR (prt.quantity - COALESCE(prt.poQuantityReceived, 0) > 0))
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
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :cid
              AND (pot.id IN (:ids))
            """)
    Stream<PoTransactionDTO> getByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    Optional<PoTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<PoTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<PoTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    Stream<PoTransaction> findByCompanyIdAndPoHeaderId(Long cid, Long poHeaderId);

    void deleteByCompanyIdAndIdIn(Long companyId, Set<Long> ids);

    @Query("""
            SELECT pot
            FROM PoTransaction pot
            WHERE pot.companyId = :companyId
              AND (pot.poHeaderId = :poHeaderId)
              AND (-1 IN :ignoreIds OR pot.id NOT IN :ignoreIds)
            """)
    Stream<PoTransaction> getPoTransactionBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
            SELECT pot
            FROM PoTransaction pot
            WHERE pot.companyId = :companyId
              AND (pot.refCode IN :prTransactionCodes)
              AND (-1 IN :ignoreIds OR pot.id NOT IN :ignoreIds)
            """)
    Stream<PoTransaction> getPoTransactionBy(
            @Param("companyId") Long companyId,
            @Param("prTransactionCodes") Set<String> prTransactionCodes,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
            SELECT pot
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :companyId
              AND (-1 IN :poHeaderIds OR pot.poHeaderId IN :poHeaderIds)
              AND (-1 IN :ignoreIds OR pot.id NOT IN :ignoreIds)
              AND (-1 = :status OR pot.status = :status)
            """)
    Stream<PoTransaction> getPoTransactionBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderIds") Set<Long> poHeaderIds,
            @Param("ignoreIds") Set<Long> ignoreIds,
            @Param("status") Integer status
    );

    @Query("""
            SELECT pot
            FROM PoTransaction pot
            WHERE pot.companyId = :companyId
              AND (pot.id IN :ids)
            """)
    Stream<PoTransaction> getPoTransactionByIds(
            @Param("companyId") Long companyId,
            @Param("ids") Set<Long> ids
    );


    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :cid
              AND (-1 = :siteId OR pot.siteId = :siteId)
              AND (pot.poHeaderId IN :headerIds)
              AND (pot.status = 1)
            """)
    Stream<PoTransactionDTO> getListDataByHeaderIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("headerIds") Set<Long> headerIds
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :cid
              AND (-1 = :siteId OR pot.siteId = :siteId)
              AND (-1 IN :transactionIds OR pot.id IN :transactionIds)
              AND (pot.status = 1)
            """)
    Stream<PoTransactionDTO> getListDataByTransactionIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("transactionIds") Set<Long> transactionIds
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :companyId
              AND (poh.code = :poHeaderCode)
              AND (-1 = :status OR pot.status = :status)
            """)
    Stream<PoTransactionDTO> getPoTransactionBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderCode") String poHeaderCode,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :companyId
              AND (-1 = :poHeaderId OR pot.poHeaderId = :poHeaderId)
              AND (-1 IN :ids OR pot.id IN :ids)
              AND (-1 IN :poHeaderIds OR pot.poHeaderId IN :poHeaderIds)
              AND (-1 = :status OR pot.status = :status)
            """)
    Stream<PoTransactionDTO> getPoTransactionDTOsBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("ids") Set<Long> ids,
            @Param("poHeaderIds") Set<Long> poHeaderIds,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :companyId
              AND (-1 IN :poHeaderId OR poh.id IN :poHeaderId)
              AND (-1 IN :ignoreIds OR pot.id NOT IN :ignoreIds)
            """)
    Stream<PoTransactionDTO> getPoTransactionDTOsBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                pot.id, pot.code, pot.poHeaderId, poh.code,
                pot.refId, pot.refCode, pot.refHeaderCode, pot.itemId, pot.itemCode, pot.itemName,
                pot.siteId, pot.warehouseId, pot.unit, pot.quantity, pot.grQuantityReceived,
                pot.unitCost, pot.taxType, pot.taxRate, pot.taxAmount, pot.totalAmountAfterTax,
                pot.totalAmount, pot.description,
                pot.companyId, pot.createDate, pot.createBy, pot.modifiedDate,
                pot.updateBy, pot.version, pot.status
            )
            FROM PoTransaction pot
            JOIN PoHeader poh ON pot.poHeaderId = poh.id
            WHERE pot.companyId = :companyId
              AND (-1 IN :poHeaderIds OR pot.poHeaderId IN :poHeaderIds)
              AND (-1 IN :ignoreIds OR pot.id NOT IN :ignoreIds)
              AND (-1 = :status OR pot.status = :status)
            """)
    Stream<PoTransactionDTO> getPoTransactionDTOsBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderIds") Set<Long> poHeaderIds,
            @Param("ignoreIds") Set<Long> ignoreIds,
            @Param("status") Integer status
    );

}
