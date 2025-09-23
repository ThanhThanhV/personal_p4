package com.xdp.po.repository;

import com.xdp.po.dto.response.BasePrItem;
import com.xdp.po.model.PrItem;
import com.xdp.lib.repo.BaseRepo;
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
    
    List<PrItem> findByCompanyIdAndPrId(Long cid, Long prId);
    
    @Query("select i from PrItem i where i.companyId = :companyId and i.prId in :prIds")
    List<PrItem> findByPrIds(@Param("companyId") Long companyId, @Param("prIds") Set<Long> prIds);
    
    @Query("select new com.xdp.po.dto.response.BasePrItem(i.id, i.prId, i.itemId, i.unit, i.unitCost, i.quantity, i.description, i.status) " +
           "from PrItem i where i.companyId = :cid and i.id in :ids")
    Stream<BasePrItem> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);
    
    @Query("select i from PrItem i where i.companyId = :companyId and " +
           "(:prId is null or i.prId = :prId) and " +
           "(:itemId is null or i.itemId like %:itemId%) and " +
           "(:status is null or i.status = :status)")
    Page<PrItem> search(
            @Param("companyId") Long companyId,
            @Param("prId") Long prId,
            @Param("itemId") String itemId,
            @Param("status") Integer status,
            Pageable pageable);
}
