package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.GrTransaction;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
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
public interface GrTransactionRepo extends BaseRepo<GrTransaction, Long> {

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.headerId = :headerId)
              AND (:itemId = -1L OR grt.itemId = :itemId)
              AND (:siteId = -1L OR grt.siteId = :siteId)
              AND (:warehouseId = -1L OR grt.warehouseId = :warehouseId)
              AND (:status = -1 OR grt.status = :status)
            """)
    Page<GrTransactionDTO> search(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode, pot.refHeaderCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, pot.unit, pot.taxType, pot.orgId, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            INNER JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            WHERE grt.companyId = :cid
              AND (poh.supplier = :supplier)
              AND ('#' IN :grHeaderCodes OR grh.code IN :grHeaderCodes)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
              AND (grh.documentDate >= COALESCE(:fromDocumentDate, grh.documentDate))
              AND (grh.documentDate <= COALESCE(:toDocumentDate, grh.documentDate))
              AND (-1 = :status OR grh.status = :status)
            """)
    Stream<GrTransactionDTO> getListBy(
            @Param("cid") Long cid,
            @Param("supplier") String supplier,
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            @Param("fromDocumentDate") Date fromDocumentDate,
            @Param("toDocumentDate") Date toDocumentDate,
            @Param("status") Integer status
    );

    Optional<GrTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<GrTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    Stream<GrTransaction> findByCompanyIdAndHeaderId(Long cid, Long headerId);

    void deleteByCompanyIdAndIdIn(Long companyId, Set<Long> ids);

    @Query("""
            SELECT grt
            FROM GrTransaction grt
            WHERE grt.companyId = :cid
              AND (grt.headerId = :headerId)
              AND (-1 IN :ignoreIds OR grt.id NOT IN :ignoreIds)
            """)
    Stream<GrTransaction> getGrTransactionBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    /*@Query("""
            SELECT grt
            FROM GrTransaction grt
            WHERE grt.companyId = :cid
              AND (grt.refCode IN :poTransactionCodes)
              AND (-1 IN :ignoreIds OR grt.id NOT IN :ignoreIds)
            """)
    Stream<GrTransaction> getGrTransactionBy(
            @Param("cid") Long cid,
            @Param("poTransactionCodes") Set<String> poTransactionCodes,
            @Param("ignoreIds") Set<Long> ignoreIds
    );*/

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.code = :code)
              AND (grt.status IN (1, 2, 5))
            """)
    Optional<GrTransactionDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.code IN :codes)
              AND (grt.status IN (1, 2, 5))
            """)
    Stream<GrTransactionDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.headerCode = :headerCode)
              AND (-1 = :status OR grt.status = :status)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerCode") String headerCode,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.headerId = :headerId)
              AND (-1 IN :ignoreIds OR grt.id NOT IN :ignoreIds)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1 = :headerId OR grt.headerId = :headerId)
              AND (-1 IN :ids OR grt.id IN :ids)
              AND (-1 IN :headerIds OR grt.headerId IN :headerIds)
              AND (-1 = :status OR grt.status = :status)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ids") Set<Long> ids,
            @Param("headerIds") Set<Long> headerIds,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1 = :siteId OR grt.siteId = :siteId)
              AND (grt.headerId IN :headerIds)
              AND (grt.status = 1)
            """)
    Stream<GrTransactionDTO> getListDataByHeaderIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("headerIds") Set<Long> headerIds
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1 = :siteId OR grt.siteId = :siteId)
              AND (-1 IN :transactionIds OR grt.id IN :transactionIds)
              AND (grt.status = 1)
            """)
    Stream<GrTransactionDTO> getListDataByTransactionIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("transactionIds") Set<Long> transactionIds
    );

    /*@Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND grt.refId IN :poTransactionIds
              AND grh.status NOT IN (0, 3, 4)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("poTransactionIds") Set<Long> poTransactionIds
    );*/

    /*@Query("""
                SELECT COALESCE(SUM(grt.quantity), 0)
                FROM GrTransaction grt
                JOIN GrHeader grh ON grh.id = grt.headerId
                WHERE grt.companyId = :cid
                    AND (grt.refId = :poTransactionId)
                    AND (-1 = :ignoreId OR grt.id <> :ignoreId)
                    AND (grh.status NOT IN (0, 3, 4))
            """)
    Double sumQuantityReceivedByPoTransactionId(
            @Param("cid") Long cid,
            @Param("ignoreId") Long ignoreId,
            @Param("poTransactionId") Long poTransactionId
    );*/

    /*@Query("""
                SELECT grt.refId, COALESCE(SUM(grt.quantity), 0)
                FROM GrTransaction grt
                JOIN GrHeader grh ON grh.id = grt.headerId
                WHERE grt.companyId = :cid
                  AND (grt.refHeaderCode = :poHeaderCode)
                  AND (-1 IN :ignoreIds OR grt.id NOT IN (:ignoreIds))
                  AND (grh.status NOT IN (0, 3, 4))
                GROUP BY grt.refId
            """)
    List<Object[]> sumQuantityReceivedByPoHeaderId(
            @Param("cid") Long cid,
            @Param("poHeaderCode") String poHeaderCode
    );*/

    /*@Query("""
                SELECT grt.refId, COALESCE(SUM(grt.quantity), 0)
                FROM GrTransaction grt
                JOIN GrHeader grh ON grh.id = grt.headerId
                WHERE grt.companyId = :cid
                  AND (grt.refId IN :poTransactionIds)
                  AND (grh.status NOT IN (0, 3, 4))
                GROUP BY grt.refId
            """)
    List<Object[]> sumQuantityReceivedByPoTransactionIds(
            @Param("cid") Long cid,
            @Param("poTransactionIds") Set<Long> poTransactionIds
    );*/

}
