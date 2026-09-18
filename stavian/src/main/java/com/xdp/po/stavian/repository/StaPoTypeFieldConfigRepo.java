package com.xdp.po.stavian.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.stavian.model.StaPoTypeFieldConfig;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StaPoTypeFieldConfigRepo extends BaseRepo<StaPoTypeFieldConfig, Long> {

    // status = 1 nghĩa là cấu hình đang active
    @Query("SELECT c FROM StaPoTypeFieldConfig c WHERE c.companyId = :companyId AND c.poType = :poType " +
            "AND c.fieldScope = :fieldScope AND c.required = true AND c.status = 1")
    List<StaPoTypeFieldConfig> findRequiredFields(@Param("companyId") Long companyId,
                                                    @Param("poType") String poType,
                                                    @Param("fieldScope") String fieldScope);
}
