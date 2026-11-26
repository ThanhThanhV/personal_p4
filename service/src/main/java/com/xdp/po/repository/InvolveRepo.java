package com.xdp.po.repository;

import com.xdp.po.model.Involve;
import com.xdp.po.model.ItemPriceBank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface InvolveRepo extends JpaRepository<Involve, Long> {

    Set<Involve> findByCompanyIdAndEntityId(Long companyId, Long entityId);

    Set<Involve> findByCompanyIdAndEntityAndEntityIdIn(Long companyId, String entity, Set<Long> entityIds);
}
