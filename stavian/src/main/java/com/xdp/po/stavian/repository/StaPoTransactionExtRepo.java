package com.xdp.po.stavian.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.stavian.model.StaPoTransactionExt;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StaPoTransactionExtRepo extends BaseRepo<StaPoTransactionExt, Long> {

    Optional<StaPoTransactionExt> findByCompanyIdAndId(Long companyId, Long id);

    @Query("SELECT c FROM StaPoTransactionExt c WHERE c.companyId = :companyId AND c.poTransactionId = :poTransactionId")
    Optional<StaPoTransactionExt> findByCompanyIdAndPoTransactionId(@Param("companyId") Long companyId,
                                                                      @Param("poTransactionId") Long poTransactionId);
}
