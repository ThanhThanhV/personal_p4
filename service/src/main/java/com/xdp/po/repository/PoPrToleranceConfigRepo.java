package com.xdp.po.repository;

import com.xdp.po.model.PoPrToleranceConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PoPrToleranceConfigRepo extends JpaRepository<PoPrToleranceConfig, Long> {
    Optional<PoPrToleranceConfig> findByCompanyId(Long companyId);
}
