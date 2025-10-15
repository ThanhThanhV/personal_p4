package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.GrnTransaction;
import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface GrnTransactionRepo extends BaseRepo<GrnTransaction, Long> {

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnTransactionDTO(
                grnt.id, grnt.code, grnt.grnHeaderId, grnt.grnHeaderCode, grnt.poHeaderId, grnt.poHeaderCode, grnt.poTransactionId,
                grnt.itemId, grnt.itemCode, grnt.itemName, grnt.siteId, grnt.warehouseId, grnt.unit,
                grnt.location, pot.quantity, pot.quantityReceived, grnt.quantity, grnt.unitCost, grnt.totalAmount,
                grnt.companyId, grnt.createDate, grnt.createBy, grnt.modifiedDate,
                grnt.updateBy, grnt.version, grnt.status
            )
            FROM GrnTransaction grnt
            LEFT JOIN PoTransaction pot ON grnt.poTransactionId = pot.id
            WHERE grnt.companyId = :cid
              AND (grnt.grnHeaderId = :grnHeaderId)
              AND (:itemId = -1L OR grnt.itemId = :itemId)
              AND (:siteId = -1L OR grnt.siteId = :siteId)
              AND (:warehouseId = -1L OR grnt.warehouseId = :warehouseId)
              AND (:status = -1 OR grnt.status = :status)
            """)
    Page<GrnTransactionDTO> search(
            @Param("cid") Long cid,
            @Param("grnHeaderId") Long grnHeaderId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("status") Integer status,
            Pageable pageable
    );

    Optional<GrnTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrnTransaction> findByCompanyIdAndGrnHeaderId(Long cid, Long grnHeaderId);

    void deleteByCompanyIdAndIdIn(Long companyId, Set<Long> ids);

    @Query("""
            SELECT grnt
            FROM GrnTransaction grnt
            WHERE grnt.companyId = :cid
              AND (grnt.grnHeaderId = :grnHeaderId)
              AND (-1 IN :ignoreIds OR grnt.id NOT IN :ignoreIds)
            """)
    Stream<GrnTransaction> getGrnTransactionBy(
            @Param("cid") Long cid,
            @Param("grnHeaderId") Long grnHeaderId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnTransactionDTO(
                grnt.id, grnt.code, grnt.grnHeaderId, grnt.grnHeaderCode, grnt.poHeaderId, grnt.poHeaderCode, grnt.poTransactionId,
                grnt.itemId, grnt.itemCode, grnt.itemName, grnt.siteId, grnt.warehouseId, grnt.unit,
                grnt.location, pot.quantity, pot.quantityReceived, grnt.quantity, grnt.unitCost, grnt.totalAmount,
                grnt.companyId, grnt.createDate, grnt.createBy, grnt.modifiedDate,
                grnt.updateBy, grnt.version, grnt.status
            )
            FROM GrnTransaction grnt
            LEFT JOIN PoTransaction pot ON grnt.poTransactionId = pot.id
            WHERE grnt.companyId = :cid
              AND (grnt.code = :code)
              AND (grnt.status IN (1, 2, 5))
            """)
    Optional<GrnTransactionDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnTransactionDTO(
                grnt.id, grnt.code, grnt.grnHeaderId, grnt.grnHeaderCode, grnt.poHeaderId, grnt.poHeaderCode, grnt.poTransactionId,
                grnt.itemId, grnt.itemCode, grnt.itemName, grnt.siteId, grnt.warehouseId, grnt.unit,
                grnt.location, pot.quantity, pot.quantityReceived, grnt.quantity, grnt.unitCost, grnt.totalAmount,
                grnt.companyId, grnt.createDate, grnt.createBy, grnt.modifiedDate,
                grnt.updateBy, grnt.version, grnt.status
            )
            FROM GrnTransaction grnt
            LEFT JOIN PoTransaction pot ON grnt.poTransactionId = pot.id
            WHERE grnt.companyId = :cid
              AND (grnt.code IN :codes)
              AND (grnt.status IN (1, 2, 5))
            """)
    Stream<GrnTransactionDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnTransactionDTO(
                grnt.id, grnt.code, grnt.grnHeaderId, grnt.grnHeaderCode, grnt.poHeaderId, grnt.poHeaderCode, grnt.poTransactionId,
                grnt.itemId, grnt.itemCode, grnt.itemName, grnt.siteId, grnt.warehouseId, grnt.unit,
                grnt.location, pot.quantity, pot.quantityReceived, grnt.quantity, grnt.unitCost, grnt.totalAmount,
                grnt.companyId, grnt.createDate, grnt.createBy, grnt.modifiedDate,
                grnt.updateBy, grnt.version, grnt.status
            )
            FROM GrnTransaction grnt
            LEFT JOIN PoTransaction pot ON grnt.poTransactionId = pot.id
            WHERE grnt.companyId = :cid
              AND (grnt.grnHeaderCode = :grnHeaderCode)
              AND (-1 = :status OR grnt.status = :status)
            """)
    Stream<GrnTransactionDTO> getGrnTransactionBy(
            @Param("cid") Long cid,
            @Param("grnHeaderCode") String grnHeaderCode,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnTransactionDTO(
                grnt.id, grnt.code, grnt.grnHeaderId, grnt.grnHeaderCode, grnt.poHeaderId, grnt.poHeaderCode, grnt.poTransactionId,
                grnt.itemId, grnt.itemCode, grnt.itemName, grnt.siteId, grnt.warehouseId, grnt.unit,
                grnt.location, pot.quantity, pot.quantityReceived, grnt.quantity, grnt.unitCost, grnt.totalAmount,
                grnt.companyId, grnt.createDate, grnt.createBy, grnt.modifiedDate,
                grnt.updateBy, grnt.version, grnt.status
            )
            FROM GrnTransaction grnt
            LEFT JOIN PoTransaction pot ON grnt.poTransactionId = pot.id
            WHERE grnt.companyId = :cid
              AND (-1 = :grnHeaderId OR grnt.grnHeaderId = :grnHeaderId)
              AND (-1 IN :ids OR grnt.id IN :ids)
              AND (-1 IN :grnHeaderIds OR grnt.grnHeaderId IN :grnHeaderIds)
              AND (-1 = :status OR grnt.status = :status)
            """)
    Stream<GrnTransactionDTO> getGrnTransactionBy(
            @Param("cid") Long cid,
            @Param("grnHeaderId") Long grnHeaderId,
            @Param("ids") Set<Long> ids,
            @Param("grnHeaderIds") Set<Long> grnHeaderIds,
            @Param("status") Integer status
    );

    @Query("""
                SELECT NEW com.xdp.scm_po.sdk.dto.GrnTransactionDTO(
                    grnt.id, grnt.code, grnt.grnHeaderId, grnt.grnHeaderCode, grnt.poHeaderId, grnt.poHeaderCode, grnt.poTransactionId,
                    grnt.itemId, grnt.itemCode, grnt.itemName, grnt.siteId, grnt.warehouseId, grnt.unit,
                    grnt.location, pot.quantity, pot.quantityReceived, grnt.quantity, grnt.unitCost, grnt.totalAmount,
                    grnt.companyId, grnt.createDate, grnt.createBy, grnt.modifiedDate,
                    grnt.updateBy, grnt.version, grnt.status
                )
                FROM GrnTransaction grnt
                JOIN GrnHeader grnh ON grnh.id = grnt.grnHeaderId
                LEFT JOIN PoTransaction pot ON grnt.poTransactionId = pot.id
                WHERE grnt.companyId = :cid
                  AND grnt.poTransactionId IN :poTransactionIds
                  AND grnh.status NOT IN (0, 3, 4)
            """)
    Stream<GrnTransactionDTO> getGrnTransactionBy(
            @Param("cid") Long cid,
            @Param("poTransactionIds") Set<Long> poTransactionIds
    );

    @Query("""
                SELECT COALESCE(SUM(grnt.quantity), 0)
                FROM GrnTransaction grnt
                JOIN GrnHeader grnh ON grnh.id = grnt.grnHeaderId
                WHERE grnt.companyId = :cid
                    AND (grnt.poTransactionId = :poTransactionId)
                    AND (-1 = :ignoreId OR grnt.id <> :ignoreId)
                    AND (grnh.status NOT IN (0, 3, 4))
            """)
    Double sumQuantityReceivedByPoTransactionId(
            @Param("cid") Long cid,
            @Param("ignoreId") Long ignoreId,
            @Param("poTransactionId") Long poTransactionId
    );

    @Query("""
                SELECT grnt.poTransactionId, COALESCE(SUM(grnt.quantity), 0)
                FROM GrnTransaction grnt
                JOIN GrnHeader grnh ON grnh.id = grnt.grnHeaderId
                WHERE grnt.companyId = :cid
                  AND (grnt.poHeaderId = :poHeaderId)
                  AND (-1 IN :ignoreIds OR grnt.id NOT IN (:ignoreIds))
                  AND (grnh.status NOT IN (0, 3, 4))
                GROUP BY grnt.poTransactionId
            """)
    List<Object[]> sumQuantityReceivedByPoHeaderId(
            @Param("cid") Long cid,
            @Param("poHeaderId") Long poHeaderId
    );

    @Query("""
                SELECT grnt.poTransactionId, COALESCE(SUM(grnt.quantity), 0)
                FROM GrnTransaction grnt
                JOIN GrnHeader grnh ON grnh.id = grnt.grnHeaderId
                WHERE grnt.companyId = :cid
                  AND (grnt.poTransactionId IN :poTransactionIds)
                  AND (-1 IN :ignoreIds OR grnt.id NOT IN (:ignoreIds))
                  AND (grnh.status NOT IN (0, 3, 4))
                GROUP BY grnt.poTransactionId
            """)
    List<Object[]> sumQuantityReceivedByPoTransactionIds(
            @Param("cid") Long cid,
            @Param("ignoreIds") Set<Long> ignoreIds,
            @Param("poTransactionIds") Set<Long> poTransactionIds
    );

}
