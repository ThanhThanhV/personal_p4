package com.xdp.po.repository;

import com.xdp.po.model.PoPrAmountUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PoPrAmountUsageRepo extends JpaRepository<PoPrAmountUsage, Long> {

    Optional<PoPrAmountUsage> findByPoDetailId(Long poDetailId);

    List<PoPrAmountUsage> findByPoHeaderId(Long poHeaderId);

    void deleteByPoHeaderId(Long poHeaderId);

    void deleteByPoDetailIdIn(Set<Long> poDetailIds);

    @Query("SELECT COALESCE(SUM(u.amount), 0) FROM PoPrAmountUsage u " +
            "WHERE u.prDetailId = :prDetailId AND u.poDetailId NOT IN :excludePoDetailIds")
    BigDecimal sumAmount(@Param("prDetailId") Long prDetailId, @Param("excludePoDetailIds") Set<Long> excludePoDetailIds);
}
