package com.xdp.po.repository;

import com.xdp.po.model.LogSyncData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LogSyncDataRepo extends JpaRepository<LogSyncData, Long> {

}
