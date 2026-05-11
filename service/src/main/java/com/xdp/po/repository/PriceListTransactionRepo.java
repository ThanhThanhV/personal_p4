package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PriceListCheckDTO;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.model.PriceListTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PriceListTransactionRepo extends BaseRepo<PriceListTransaction, Long> {

    Optional<PriceListTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<PriceListTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Modifying
    @Transactional
    @Query("""
                UPDATE PriceListTransaction t
                   SET t.status = :status
                 WHERE t.companyId = :cid
                   AND t.headerId = :headerId
            """)
    void updateStatusByHeaderId(@Param("cid") Long cid,
                                @Param("headerId") Long headerId,
                                @Param("status") Integer status);

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListTransactionDTO(
                plt.id, plt.headerId, plt.headerCode,
                plt.itemId, plt.itemCode, plt.itemName,
                plt.unit, plt.unitBase, plt.unitCost, plt.description,
                plt.companyId, plt.createDate, plt.createBy, plt.modifiedDate,
                plt.updateBy, plt.version, plt.status
            )
            FROM PriceListTransaction plt
            JOIN PriceListHeader plh ON plh.id = plt.headerId
            WHERE plt.companyId = :cid
              AND (plt.headerId IN (:headerIds))
            """)
    Stream<PriceListTransactionDTO> findByHeaderIds(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListTransactionDTO(
                plt.id, plt.headerId, plt.headerCode,
                plt.itemId, plt.itemCode, plt.itemName,
                plt.unit, plt.unitBase, plt.unitCost, plt.description,
                plt.companyId, plt.createDate, plt.createBy, plt.modifiedDate,
                plt.updateBy, plt.version, plt.status
            )
            FROM PriceListTransaction plt
            JOIN PriceListHeader plh ON plh.id = plt.headerId
            WHERE plt.companyId = :cid
              AND (plt.id IN (:ids))
            """)
    Stream<PriceListTransactionDTO> getByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListTransactionDTO(
                plt.id, plt.headerId, plt.headerCode,
                plt.itemId, plt.itemCode, plt.itemName,
                plt.unit, plt.unitBase, plt.unitCost, plt.description,
                plt.companyId, plt.createDate, plt.createBy, plt.modifiedDate,
                plt.updateBy, plt.version, plt.status
            )
            FROM PriceListTransaction plt
            JOIN PriceListHeader plh ON plh.id = plt.headerId
            WHERE plt.companyId = :cid
              AND (plt.headerId = :headerId)
            """)
    Stream<PriceListTransactionDTO> getByHeaderId(@Param("cid") Long cid, @Param("headerId") Long headerId);

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListTransactionDTO(
                plt.id, plt.headerId, plt.headerCode,
                plt.itemId, plt.itemCode, plt.itemName,
                plt.unit, plt.unitBase, plt.unitCost, plt.description,
                plt.companyId, plt.createDate, plt.createBy, plt.modifiedDate,
                plt.updateBy, plt.version, plt.status
            )
            FROM PriceListTransaction plt
            JOIN PriceListHeader plh ON plh.id = plt.headerId
            WHERE plt.companyId = :cid
              AND (plt.headerCode = :headerCode)
            """)
    Stream<PriceListTransactionDTO> getByHeaderCode(@Param("cid") Long cid, @Param("headerCode") String headerCode);

    @Query(
            value = """
                    SELECT NEW com.xdp.po.dto.PriceListTransactionDTO(
                        plt.id, plt.headerId, plt.headerCode,
                        plt.itemId, plt.itemCode, plt.itemName,
                        plt.unit, plt.unitBase, plt.unitCost, plt.description,
                        plt.companyId, plt.createDate, plt.createBy, plt.modifiedDate,
                        plt.updateBy, plt.version, plt.status
                    )
                    FROM PriceListTransaction plt
                    JOIN PriceListHeader plh ON plt.headerId = plh.id
                    WHERE plt.companyId = :cid
                      AND (-1L = :headerId OR plt.headerId = :headerId)
                      AND (-1L = :itemId OR plt.itemId = :itemId)
                      AND (-1 = :status OR plt.status = :status)
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT plt.id)
                    FROM PriceListTransaction plt
                    JOIN PriceListHeader plh ON plt.headerId = plh.id
                    WHERE plt.companyId = :cid
                      AND (-1L = :headerId OR plt.headerId = :headerId)
                      AND (-1L = :itemId OR plt.itemId = :itemId)
                      AND (-1 = :status OR plt.status = :status)
                    """
    )
    Page<PriceListTransactionDTO> search(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemId") Long itemId,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListTransactionDTO(
                plt.id, plt.headerId, plt.headerCode,
                plt.itemId, plt.itemCode, plt.itemName,
                plt.unit, plt.unitBase, plt.unitCost, plt.description,
                plt.companyId, plt.createDate, plt.createBy, plt.modifiedDate,
                plt.updateBy, plt.version, plt.status
            )
            FROM PriceListTransaction plt
            JOIN PriceListHeader plh ON plt.headerId = plh.id
            WHERE plt.companyId = :cid
              AND (plt.headerId = :headerId)
              AND (-1 IN :ignoreIds OR plt.id NOT IN :ignoreIds)
            """)
    Stream<PriceListTransactionDTO> getPriceListTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
                SELECT NEW com.xdp.po.dto.PriceListCheckDTO(
                    h.supplier, t.itemId, t.itemCode, t.itemName,
                    h.fromEffectiveDate, h.toEffectiveDate
                )
                FROM PriceListTransaction t
                JOIN PriceListHeader h ON t.headerId = h.id
                WHERE h.companyId = :cid
                    AND h.supplier IN :suppliers
                    AND t.itemId IN :itemIds
                    AND h.status = 1
                    AND t.status = 1
                    AND (
                        (h.toEffectiveDate IS NULL OR h.toEffectiveDate >= :fromEffectiveDate)
                        AND h.fromEffectiveDate <= COALESCE(:toEffectiveDate, h.fromEffectiveDate)
                    )
                    AND (-1L IN :ignoreIds OR t.id NOT IN :ignoreIds)
            """)
    Stream<PriceListCheckDTO> findCheckData(
            Long cid,
            Set<String> suppliers,
            Set<Long> itemIds,
            Instant fromEffectiveDate,
            Instant toEffectiveDate,
            Set<Long> ignoreIds
    );

}
