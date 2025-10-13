package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.PoTransaction;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PoTransactionRepo extends BaseRepo<PoTransaction, Long> {

    @Query("""
            SELECT poi
            FROM PoTransaction poi
            WHERE poi.companyId = :companyId
              AND (poi.poHeaderId = :poHeaderId)
              AND (:itemId = -1L OR poi.itemId = :itemId)
              AND (:siteId = -1L OR poi.siteId = :siteId)
              AND (:warehouseId = -1L OR poi.warehouseId = :warehouseId)
              AND (:status = -1 OR poi.status = :status)
            """)
    Page<PoTransaction> search(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("status") Integer status,
            Pageable pageable
    );

    Optional<PoTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<PoTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<PoTransaction> findByCompanyIdAndPoHeaderId(Long cid, Long poHeaderId);

    void deleteByCompanyIdAndIdIn(Long companyId, Set<Long> ids);

    @Query("""
            SELECT poi
            FROM PoTransaction poi
            WHERE poi.companyId = :companyId
              AND (poi.poHeaderId = :poHeaderId)
              AND (-1 IN :ignoreIds OR poi.id NOT IN :ignoreIds)
            """)
    Stream<PoTransaction> getPoTransactionBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                poi.id, poi.poHeaderId, poh.code, poi.prCode, poi.prHeaderId, poi.prTransactionId, poi.itemId, poi.itemName,
                poi.siteId, poi.warehouseId, poi.unit, poi.quantity, poi.quantityReceived, poi.unitCost, poi.totalAmount,
                poi.companyId, poi.createDate, poi.createBy, poi.modifiedDate,
                poi.updateBy, poi.version, poi.status
            )
            FROM PoTransaction poi
            JOIN PoHeader poh ON poi.poHeaderId = poh.id
            WHERE poi.companyId = :companyId
              AND (poh.code = :poHeaderCode)
              AND (-1 = :status OR poi.status = :status)
            """)
    Stream<PoTransactionDTO> getPoTransactionBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderCode") String poHeaderCode,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PoTransactionDTO(
                poi.id, poi.poHeaderId, poh.code, poi.prCode, poi.prHeaderId, poi.prTransactionId, poi.itemId, poi.itemName,
                poi.siteId, poi.warehouseId, poi.unit, poi.quantity, poi.quantityReceived, poi.unitCost, poi.totalAmount,
                poi.companyId, poi.createDate, poi.createBy, poi.modifiedDate,
                poi.updateBy, poi.version, poi.status
            )
            FROM PoTransaction poi
            JOIN PoHeader poh ON poi.poHeaderId = poh.id
            WHERE poi.companyId = :companyId
              AND (-1 = :poHeaderId OR poi.poHeaderId = :poHeaderId)
              AND (-1 IN :ids OR poi.id IN :ids)
              AND (-1 IN :poHeaderIds OR poi.poHeaderId IN :poHeaderIds)
              AND (-1 = :status OR poi.status = :status)
            """)
    Stream<PoTransactionDTO> getPoTransactionBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("ids") Set<Long> ids,
            @Param("poHeaderIds") Set<Long> poHeaderIds,
            @Param("status") Integer status
    );

}
