package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PrItemDTO;
import com.xdp.po.dto.response.BasePrItem;
import com.xdp.po.model.PrItem;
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
public interface PrItemRepo extends BaseRepo<PrItem, Long> {
    Optional<PrItem> findByCompanyIdAndId(Long cid, Long id);

    Stream<PrItem> findByCompanyIdAndPrId(Long cid, Long prId);

    @Query("select pi from PrItem pi where pi.companyId = :companyId and pi.prId in :prIds")
    List<PrItem> findByPrIds(@Param("companyId") Long companyId, @Param("prIds") Set<Long> prIds);

    @Query("select new com.xdp.po.dto.response.BasePrItem(pi.id, pi.prId, pi.itemId, pi.unitBase, pi.unitCost, pi.quantity, pi.description, pi.status) " +
            "from PrItem pi where pi.companyId = :cid and pi.id in :ids")
    Stream<BasePrItem> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("select pi from PrItem pi where pi.companyId = :companyId and " +
            "(:prId is null or pi.prId = :prId) and " +
            "(:itemId is null or pi.itemId = :itemId) and " +
            "(:status is null or pi.status = :status)")
    Page<PrItem> search(
            @Param("companyId") Long companyId,
            @Param("prId") Long prId,
            @Param("itemId") Long itemId,
            @Param("status") Integer status,
            Pageable pageable);

    @Query("""
            SELECT NEW com.xdp.po.dto.PrItemDTO(
                pi.id, pi.prId, pi.itemId, pi.itemName, pi.unitRequest, pi.unitBase,
                pi.unitCost, pi.quantity, pi.totalAmount, pi.baseAmount,
                pi.companyId, pi.createDate, pi.createBy, pi.modifiedDate,
                pi.updateBy, pi.version, pi.status
            )
            FROM PrItem pi
            JOIN PrHeader ph ON pi.prId = ph.id
            WHERE ph.companyId = :companyId
              AND ph.status = 5
              AND (
                LOWER(CONCAT(COALESCE(ph.code, ''), COALESCE(ph.name, ''), COALESCE(pi.itemName, '')))
                LIKE CONCAT('%', LOWER(:keyword), '%')
                OR :keyword = '#'
              )
              AND (:itemId = -1L OR pi.itemId = :itemId)
            """)
    Page<PrItemDTO> searchBy(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("itemId") Long itemId,
            Pageable pageable
    );

}
