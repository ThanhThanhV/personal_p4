package com.xdp.po.stavian.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.stavian.model.StaPoHeaderExt;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface StaPoHeaderExtRepo extends BaseRepo<StaPoHeaderExt, Long> {

    Optional<StaPoHeaderExt> findByCompanyIdAndId(Long companyId, Long id);

    @Query("SELECT c FROM StaPoHeaderExt c WHERE c.companyId = :companyId AND c.poHeaderId = :poHeaderId")
    Optional<StaPoHeaderExt> findByCompanyIdAndPoHeaderId(@Param("companyId") Long companyId,
                                                           @Param("poHeaderId") Long poHeaderId);

    // TASK-007946 — batch-load cho trang danh sách PO (search/list), tránh N+1 gọi lẻ từng header.
    @Query("SELECT c FROM StaPoHeaderExt c WHERE c.companyId = :companyId AND c.poHeaderId IN :poHeaderIds")
    List<StaPoHeaderExt> findByCompanyIdAndPoHeaderIdIn(@Param("companyId") Long companyId,
                                                         @Param("poHeaderIds") Set<Long> poHeaderIds);
}
