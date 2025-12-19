package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.model.GrHeader;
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
public interface GrHeaderRepo extends BaseRepo<GrHeader, Long> {

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType, grh.transCode, grh.transType,
                grh.transDate, grh.period, grh.transaction, grh.siteId, grh.currency, grh.exchangeType, grh.exchangeRate,
                grh.exchangeEffectDate, grh.documentDate, grh.expiredDate, grh.totalAmount, grh.description,
                grh.responsibleId, grh.processInstanceId, grh.state,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status
            )
            FROM GrHeader grh
            WHERE grh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(grh.code, ''), COALESCE(grh.transCode, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
               AND ('#' IN :transCodes OR grh.transCode IN :transCodes)
               AND (grh.createDate >= COALESCE(:fromDate, grh.createDate))
               AND (grh.createDate <= COALESCE(:toDate, grh.createDate))
               AND (grh.documentDate >= COALESCE(:fromDocumentDate, grh.documentDate))
               AND (grh.documentDate <= COALESCE(:toDocumentDate, grh.documentDate))
               AND ('#' IN :creators OR grh.createBy IN :creators)
               AND (-1 IN :statuses OR grh.status IN :statuses)
               AND (-1 IN :taskStatuses OR
                    EXISTS (
                        SELECT 1 FROM WorkflowActivity wa
                        INNER JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                            AND wt.status IN (:taskStatuses)
                        WHERE wa.companyId = :cid
                            AND wa.workflowProcessInstanceId = grh.processInstanceId
                    )
               )
            ORDER BY grh.createDate DESC
            """)
    Page<GrHeaderDTO> search(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("transCodes") Set<String> transCodes,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("fromDocumentDate") Date fromDocumentDate,
            @Param("toDocumentDate") Date toDocumentDate,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("taskStatuses") Set<Integer> taskStatuses,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT DISTINCT NEW com.xdp.po.dto.GrHeaderDTO(
                        grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType, grh.transCode, grh.transType,
                        grh.transDate, grh.period, grh.transaction, grh.siteId, grh.currency, grh.exchangeType, grh.exchangeRate,
                        grh.exchangeEffectDate, grh.documentDate, grh.expiredDate, grh.totalAmount, grh.description,
                        grh.responsibleId, grh.processInstanceId, grh.state,
                        grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                        grh.updateBy, grh.version, grh.status
                    )
                    FROM GrHeader grh
                    JOIN GrTransaction grt ON grt.headerId = grh.id
                    WHERE grh.companyId = :cid
                      AND (
                            LOWER(CONCAT(COALESCE(grh.code, ''), COALESCE(grh.transCode, '')))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND (-1 = :siteId OR grt.siteId = :siteId)
                      AND (grh.status = 1)
                    ORDER BY grh.createDate DESC
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT grh.id)
                    FROM GrHeader grh
                    JOIN GrTransaction grt ON grt.headerId = grh.id
                    WHERE grh.companyId = :cid
                      AND (
                            LOWER(CONCAT(COALESCE(grh.code, ''), COALESCE(grh.transCode, '')))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND (-1 = :siteId OR grt.siteId = :siteId)
                      AND (grh.status = 1)
                    ORDER BY grh.createDate DESC
                    """
    )
    Page<GrHeaderDTO> searchForRef(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            Pageable pageable
    );

    Optional<GrHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<GrHeader> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrHeader> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT DISTINCT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType, grh.transCode, grh.transType,
                grh.transDate, grh.period, grh.transaction, grh.siteId, grh.currency, grh.exchangeType, grh.exchangeRate,
                grh.exchangeEffectDate, grh.documentDate, grh.expiredDate, grh.totalAmount, grh.description,
                grh.responsibleId, grh.processInstanceId, grh.state,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status
            )
            FROM GrHeader grh
            JOIN GrTransaction grt ON grt.headerId = grh.id
            WHERE grh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(grh.code, ''), COALESCE(grh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (-1 = :siteId OR grh.siteId = :siteId)
              AND ('#' IN :ignoreTransTypes OR grh.transType NOT IN :ignoreTransTypes)
              AND (-1 = :status OR grh.status = :status)
            ORDER BY grh.createDate DESC
            """)
    Stream<GrHeaderDTO> getList(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("ignoreTransTypes") Set<String> ignoreTransTypes,
            @Param("status") Integer status
    );

    @Query("""
            SELECT DISTINCT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType, grh.transCode, grh.transType,
                grh.transDate, grh.period, grh.transaction, grh.siteId, grh.currency, grh.exchangeType, grh.exchangeRate,
                grh.exchangeEffectDate, grh.documentDate, grh.expiredDate, grh.totalAmount, grh.description,
                grh.responsibleId, grh.processInstanceId, grh.state,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status
            )
            FROM GrHeader grh
            JOIN GrTransaction grt ON grt.headerId = grh.id
            WHERE grh.companyId = :cid
              AND (grh.id IN :ids)
              AND (-1 = :status OR grh.status = :status)
            ORDER BY grh.createDate DESC
            """)
    Stream<GrHeaderDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType, grh.transCode, grh.transType,
                grh.transDate, grh.period, grh.transaction, grh.siteId, grh.currency, grh.exchangeType,
                grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate, grh.expiredDate, grh.totalAmount,
                grh.responsibleId, grh.processInstanceId, grh.state,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status
            )
            FROM GrHeader grh
            WHERE grh.companyId = :cid
                AND (grh.id = :id)
            """)
    Optional<GrHeaderDTO> getById(Long cid, Long id);

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType, grh.transCode, grh.transType,
                grh.transDate, grh.period, grh.transaction, grh.siteId, grh.currency, grh.exchangeType,
                grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate, grh.expiredDate, grh.totalAmount,
                grh.responsibleId, grh.processInstanceId, grh.state,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status
            )
            FROM GrHeader grh
            WHERE grh.companyId = :cid
                AND (grh.code = :code)
            """)
    Optional<GrHeaderDTO> getByCode(Long cid, String code);

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType, grh.transCode, grh.transType,
                grh.transDate, grh.period, grh.transaction, grh.siteId, grh.currency, grh.exchangeType,
                grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate, grh.expiredDate, grh.totalAmount,
                grh.responsibleId, grh.processInstanceId, grh.state,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status
            )
            FROM GrHeader grh
            WHERE grh.companyId = :cid
                AND (grh.code IN :codes)
                AND (grh.status IN (1, 2, 5))
            """)
    Stream<GrHeaderDTO> getByCodes(Long cid, Set<String> codes);

    @Query("""
            SELECT grh
            FROM GrHeader grh
            WHERE grh.companyId = :cid
              AND (grh.processInstanceId = :processInstanceId
                   OR (:processInstanceId = 0L AND grh.id = :id))
              AND (grh.id = :id
                   OR (:id = 0 AND grh.processInstanceId = :processInstanceId))
            """)
    Optional<GrHeader> findByCompanyIdAndIdOrProcessInstanceId(Long cid, Long id, Long processInstanceId);

}
