package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.GrnHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface GrnHeaderRepo extends BaseRepo<GrnHeader, Long> {

    @Query("""
            SELECT grnh
            FROM GrnHeader grnh
            WHERE grnh.companyId = :companyId
              AND (
                    LOWER(CONCAT(COALESCE(grnh.code, ''), COALESCE(grnh.documentNo, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
               AND (:transCode = '#' OR grnh.transCode = :transCode)
               AND (grnh.createDate >= COALESCE(:fromDate, grnh.createDate))
               AND (grnh.createDate <= COALESCE(:toDate, grnh.createDate))
               AND (grnh.documentDate >= COALESCE(:fromDocumentDate, grnh.documentDate))
               AND (grnh.documentDate <= COALESCE(:toDocumentDate, grnh.documentDate))
               AND (:status = -1 OR grnh.status = :status)
            """)
    Page<GrnHeader> search(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("transCode") String transCode,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("fromDocumentDate") Date fromDocumentDate,
            @Param("toDocumentDate") Date toDocumentDate,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT grnh
            FROM GrnHeader grnh
            WHERE grnh.companyId = :companyId
              AND (
                    LOWER(CONCAT(COALESCE(grnh.code, ''), COALESCE(grnh.documentNo, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (grnh.status = 1)
            """)
    Page<GrnHeader> searchForRef(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    Optional<GrnHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<GrnHeader> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrnHeader> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT grnh
            FROM GrnHeader grnh
            WHERE grnh.companyId = :cid
              AND (grnh.processInstanceId = :processInstanceId
                   OR (:processInstanceId = 0L AND grnh.id = :id))
              AND (grnh.id = :id
                   OR (:id = 0 AND grnh.processInstanceId = :processInstanceId))
            """)
    Optional<GrnHeader> findByCompanyIdAndIdOrProcessInstanceId(Long cid, Long id, Long processInstanceId);

}
