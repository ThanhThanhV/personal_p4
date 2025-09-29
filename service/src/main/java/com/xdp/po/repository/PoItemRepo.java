package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.PoItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PoItemRepo extends BaseRepo<PoItem, Long> {

    @Query("""
            SELECT poi
            FROM PoItem poi
            WHERE poi.companyId = :companyId
              AND (poi.poHeaderId = :poHeaderId)
              AND (:itemId = -1L OR poi.itemId = :itemId)
              AND (:siteId = -1L OR poi.siteId = :siteId)
              AND (:warehouseId = -1L OR poi.warehouseId = :warehouseId)
              AND (:status = -1 OR poi.status = :status)
            """)
    Page<PoItem> search(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("status") Integer status,
            Pageable pageable
    );

    Optional<PoItem> findByCompanyIdAndId(Long cid, Long id);

    Stream<PoItem> findByCompanyIdAndPoHeaderId(Long cid, Long poHeaderId);

    void deleteByCompanyIdAndIdIn(Long companyId, Set<Long> ids);

    @Query("""
            SELECT poi
            FROM PoItem poi
            WHERE poi.companyId = :companyId
              AND (poi.poHeaderId = :poHeaderId)
              AND (:ignoreIds = -1L OR poi.id NOT IN :ignoreIds)
            """)
    Stream<PoItem> getPoItemsBy(
            @Param("companyId") Long companyId,
            @Param("poHeaderId") Long poHeaderId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

}
