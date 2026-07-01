package com.xdp.po.repository;

import com.xdp.po.model.CompanyModuleConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompanyModuleConfigRepo extends JpaRepository<CompanyModuleConfig, Long> {
    Optional<CompanyModuleConfig> findByCompanyId(Long companyId);
}
