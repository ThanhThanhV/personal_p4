package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.response.BasePrTransaction;
import com.xdp.po.model.PrTransaction;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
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
public interface PrTransactionRepo extends BaseRepo<PrTransaction, Long> {

    Optional<PrTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<PrTransaction> findByCompanyIdAndPrHeaderId(Long cid, Long prHeaderId);

    @Query("select pi from PrTransaction pi where pi.companyId = :companyId and pi.prHeaderId in :prHeaderIds")
    List<PrTransaction> findByPrHeaderIds(@Param("companyId") Long companyId, @Param("prHeaderIds") Set<Long> prHeaderIds);

    @Query("select new com.xdp.po.dto.response.BasePrTransaction(pi.id, pi.prHeaderId, pi.itemId, pi.unitBase, pi.unitCost, pi.quantity, pi.description, pi.status) " +
            "from PrTransaction pi where pi.companyId = :cid and pi.id in :ids")
    Stream<BasePrTransaction> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("select pi from PrTransaction pi where pi.companyId = :companyId and " +
            "(:prHeaderId is null or pi.prHeaderId = :prHeaderId) and " +
            "(:itemId is null or pi.itemId = :itemId) and " +
            "(:status is null or pi.status = :status)")
    Page<PrTransaction> search(
            @Param("companyId") Long companyId,
            @Param("prHeaderId") Long prHeaderId,
            @Param("itemId") Long itemId,
            @Param("status") Integer status,
            Pageable pageable);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrTransactionDTO(
                pi.id, pi.prHeaderId, pi.itemId, pi.itemName, pi.unitRequest, pi.unitBase,
                pi.unitCost, pi.quantity, pi.totalAmount, pi.baseAmount,
                pi.companyId, pi.createDate, pi.createBy, pi.modifiedDate,
                pi.updateBy, pi.version, pi.status
            )
            FROM PrTransaction pi
            JOIN PrHeader ph ON pi.prHeaderId = ph.id
            WHERE ph.companyId = :companyId
              AND (-1L = :status OR ph.status = :status)
              AND (
                LOWER(CONCAT(COALESCE(ph.code, ''), COALESCE(ph.name, ''), COALESCE(pi.itemName, '')))
                LIKE CONCAT('%', LOWER(:keyword), '%')
                OR :keyword = '#'
              )
              AND (:itemId = -1L OR pi.itemId = :itemId)
            """)
    Page<PrTransactionDTO> searchBy(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("itemId") Long itemId,
            @Param("status") Integer status,
            Pageable pageable
    );

}
