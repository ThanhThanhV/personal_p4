package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.GrnHeader;
import com.xdp.scm_po.sdk.dto.GrnHeaderDTO;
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
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnHeaderDTO(
                grnh.id, grnh.code, grnh.name, grnh.type, grnh.refCode, grnh.refType, grnh.transCode, grnh.period,
                grnh.transaction, grnh.currency, grnh.exchangeType, grnh.exchangeRate, grnh.exchangeEffectDate,
                grnh.documentDate, grnh.expiredDate, grnh.totalAmount,
                grnh.responsibleId, grnh.processInstanceId, grnh.state,
                grnh.companyId, grnh.createDate, grnh.createBy, grnh.modifiedDate,
                grnh.updateBy, grnh.version, grnh.status
            )
            FROM GrnHeader grnh
            WHERE grnh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(grnh.code, ''), COALESCE(grnh.transCode, '')))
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
    Page<GrnHeaderDTO> search(
            @Param("cid") Long cid,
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
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnHeaderDTO(
                grnh.id, grnh.code, grnh.name, grnh.type, grnh.refCode, grnh.refType, grnh.transCode, grnh.period,
                grnh.transaction, grnh.currency, grnh.exchangeType, grnh.exchangeRate, grnh.exchangeEffectDate,
                grnh.documentDate, grnh.expiredDate, grnh.totalAmount,
                grnh.responsibleId, grnh.processInstanceId, grnh.state,
                grnh.companyId, grnh.createDate, grnh.createBy, grnh.modifiedDate,
                grnh.updateBy, grnh.version, grnh.status
            )
            FROM GrnHeader grnh
            WHERE grnh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(grnh.code, ''), COALESCE(grnh.transCode, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (grnh.status = 1)
            """)
    Page<GrnHeaderDTO> searchForRef(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    Optional<GrnHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<GrnHeader> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrnHeader> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnHeaderDTO(
                grnh.id, grnh.code, grnh.name, grnh.type, grnh.refCode, grnh.refType, grnh.transCode, grnh.period,
                grnh.transaction, grnh.currency, grnh.exchangeType, grnh.exchangeRate, grnh.exchangeEffectDate,
                grnh.documentDate, grnh.expiredDate, grnh.totalAmount,
                grnh.responsibleId, grnh.processInstanceId, grnh.state,
                grnh.companyId, grnh.createDate, grnh.createBy, grnh.modifiedDate,
                grnh.updateBy, grnh.version, grnh.status
            )
            FROM GrnHeader grnh
            WHERE grnh.companyId = :cid
                AND (grnh.code = :code)
                AND (grnh.status IN (1, 2, 5))
            """)
    Optional<GrnHeaderDTO> getByCode(Long cid, String code);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.GrnHeaderDTO(
                grnh.id, grnh.code, grnh.name, grnh.type, grnh.refCode, grnh.refType, grnh.transCode, grnh.period,
                grnh.transaction, grnh.currency, grnh.exchangeType, grnh.exchangeRate, grnh.exchangeEffectDate,
                grnh.documentDate, grnh.expiredDate, grnh.totalAmount,
                grnh.responsibleId, grnh.processInstanceId, grnh.state,
                grnh.companyId, grnh.createDate, grnh.createBy, grnh.modifiedDate,
                grnh.updateBy, grnh.version, grnh.status
            )
            FROM GrnHeader grnh
            WHERE grnh.companyId = :cid
                AND (grnh.code IN :codes)
                AND (grnh.status IN (1, 2, 5))
            """)
    Stream<GrnHeaderDTO> getByCodes(Long cid, Set<String> codes);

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
