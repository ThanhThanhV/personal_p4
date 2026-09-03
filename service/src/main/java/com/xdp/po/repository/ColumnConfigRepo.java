package com.xdp.po.repository;

import com.xdp.po.model.ColumnConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ColumnConfigRepo extends JpaRepository<ColumnConfig, Long> {

    Optional<ColumnConfig> findByCompanyIdAndIdAndStatus(Long companyId, Long id, Integer status);

    Optional<ColumnConfig> findByCompanyIdAndUserIdAndObjectTypeIdAndStatus(
            Long companyId, String userId, Integer objectTypeId, Integer status);
}
