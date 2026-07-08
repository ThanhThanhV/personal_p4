package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.InventoryReceiptReportRowDTO;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.model.GrHeader;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface GrHeaderRepo extends BaseRepo<GrHeader, Long> {

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status, grh.vendorCode, grh.receiver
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
               AND ('#' = :requestStatus OR grh.requestStatus = :requestStatus)
               AND (
                :statusWork = -1
                OR (:statusWork = 0 AND grh.createBy = :uid)
                OR (
                   :statusWork IN (1, 2)
                    AND EXISTS (
                        SELECT 1
                        FROM WorkflowTask wt
                        INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                        WHERE wt.rootId = grh.id
                            AND wi.involveType = 'user'
                            AND wi.role = 'responsible'
                            AND wi.involveId = :uid
                            AND (
                               (:statusWork = 1 AND wt.status IN (0, 1))
                               OR (:statusWork = 2 AND wt.status IN (2, 3))
                           )
                    )
                 )
                )
            ORDER BY grh.createDate DESC
            """)
    Page<GrHeaderDTO> searchWithTask(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("transCodes") Set<String> transCodes,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("fromDocumentDate") Instant fromDocumentDate,
            @Param("toDocumentDate") Instant toDocumentDate,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("requestStatus") String requestStatus,
            @Param("statusWork") Integer statusWork,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status, grh.vendorCode,grh.receiver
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
                AND ('#' = :requestStatus OR grh.requestStatus = :requestStatus)
                AND (
                    (grh.id in (
                        SELECT grt.headerId
                        FROM GrTransaction grt
                        WHERE grt.companyId = :cid
                            AND grt.refHeaderCode IN (
                                SELECT poh.code
                                FROM PoHeader poh
                                WHERE poh.companyId = :cid
                                    AND (poh.purGroupId IN (
                                        SELECT i.entityId
                                        FROM Involve i
                                        JOIN PurGroup pg ON pg.id = i.entityId
                                        WHERE i.companyId = :cid
                                            AND i.entity = 'PurGroup'
                                            AND i.involveId = :uid
                                            AND (
                                                i.role = 'admin'
                                                OR (
                                                    i.role = 'member'
                                                    AND (
                                                        (pg.permission = 'READ_ONLY' AND poh.createBy = :uid)
                                                        OR (pg.permission = 'READ_GROUP')
                                                    )
                                                )
                                            )
                                        )
                                        OR (poh.createBy = :uid AND poh.companyId = :cid)
                                    )
                                )
                        )
                    )
                    OR (grh.createBy = :uid)
                    OR (
                        EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            WHERE wt.rootId = grh.id
                                AND wi.involveType = 'user'
                                AND wi.role = 'responsible'
                                AND wi.involveId = :uid
                        )
                    )
                )
            ORDER BY grh.createDate DESC
            """)
    Page<GrHeaderDTO> searchAll(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("transCodes") Set<String> transCodes,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("fromDocumentDate") Instant fromDocumentDate,
            @Param("toDocumentDate") Instant toDocumentDate,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("requestStatus") String requestStatus,
            Pageable pageable
    );

    @Query("""
                SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                    grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                    grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                    grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                    grh.expiredDate, grh.closeDate, grh.requestStatus,
                    grh.totalAmount, grh.description, grh.responsibleId,
                    grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                    grh.updateBy, grh.version, grh.status, grh.vendorCode, grh.receiver
                )
                FROM GrHeader grh
                WHERE grh.companyId = :cid
                  AND (
                        LOWER(CONCAT(COALESCE(grh.code, ''), COALESCE(grh.transCode, '')))
                        LIKE CONCAT('%', LOWER(:keyword), '%')
                        OR :keyword = '#'
                      )
                  AND grh.transaction = :transaction
                  AND grh.status = 1
                  AND EXISTS (
                      SELECT 1
                      FROM GrTransaction grt
                      LEFT JOIN RefUsage ru ON ru.sourceTransId = grt.id
                            AND ru.sourceType = 'GR'
                            AND ru.targetType = 'INV-GR'
                      WHERE grt.headerId = grh.id
                        AND (
                            :remainingStock = FALSE
                            OR (grt.quantity - COALESCE(ru.quantity, 0)) > 0
                        )
                  )
                ORDER BY grh.createDate DESC
            """)
    Page<GrHeaderDTO> searchForRef(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("transaction") String transaction,
            @Param("remainingStock") boolean remainingStock,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status, grh.vendorCode, grh.receiver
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
                AND ('#' = :requestStatus OR grh.requestStatus = :requestStatus)
                AND (
                    (grh.id in (
                        SELECT grt.headerId
                        FROM GrTransaction grt
                        WHERE grt.companyId = :cid
                            AND grt.refHeaderCode IN (
                                SELECT poh.code
                                FROM PoHeader poh
                                WHERE poh.companyId = :cid
                                    AND (poh.purGroupId IN (
                                        SELECT i.entityId
                                        FROM Involve i
                                        JOIN PurGroup pg ON pg.id = i.entityId
                                        WHERE i.companyId = :cid
                                            AND i.entity = 'PurGroup'
                                            AND i.involveId = :uid
                                            AND (
                                                i.role = 'admin'
                                                OR (
                                                    i.role = 'member'
                                                    AND (
                                                        (pg.permission = 'READ_ONLY' AND poh.createBy = :uid)
                                                        OR (pg.permission = 'READ_GROUP')
                                                    )
                                                )
                                            )
                                        )
                                        OR (poh.createBy = :uid AND poh.companyId = :cid)
                                    )
                                )
                        )
                    )
                    OR (grh.createBy = :uid)
                    OR (
                        EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            WHERE wt.rootId = grh.id
                                AND wi.involveType = 'user'
                                AND wi.role = 'responsible'
                                AND wi.involveId = :uid
                        )
                    )
                )
            ORDER BY grh.createDate DESC
            """)
    Stream<GrHeaderDTO> listAll(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("transCodes") Set<String> transCodes,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("fromDocumentDate") Instant fromDocumentDate,
            @Param("toDocumentDate") Instant toDocumentDate,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("requestStatus") String requestStatus
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status, grh.vendorCode, grh.receiver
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
               AND ('#' = :requestStatus OR grh.requestStatus = :requestStatus)
               AND (
                :statusWork = -1
                OR (:statusWork = 0 AND grh.createBy = :uid)
                OR (
                   :statusWork IN (1, 2)
                    AND EXISTS (
                        SELECT 1
                        FROM WorkflowTask wt
                        INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                        WHERE wt.rootId = grh.id
                            AND wi.involveType = 'user'
                            AND wi.role = 'responsible'
                            AND wi.involveId = :uid
                            AND (
                               (:statusWork = 1 AND wt.status IN (0, 1))
                               OR (:statusWork = 2 AND wt.status IN (2, 3))
                           )
                    )
                 )
              )
            ORDER BY grh.createDate DESC
            """)
    Stream<GrHeaderDTO> listWithTask(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("transCodes") Set<String> transCodes,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("fromDocumentDate") Instant fromDocumentDate,
            @Param("toDocumentDate") Instant toDocumentDate,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("requestStatus") String requestStatus,
            @Param("statusWork") Integer statusWork
    );

    @Query("""
                SELECT
                    COUNT(grh.id) AS countAll,
                    SUM(
                        CASE WHEN
                            EXISTS (
                                SELECT 1
                                FROM WorkflowTask wt
                                INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                WHERE wt.rootId = grh.id
                                    AND wi.involveType = 'user'
                                    AND wi.role = 'responsible'
                                    AND wi.involveId = :uid
                                    AND wt.status IN (0, 1)
                            )
                        THEN 1 ELSE 0 END
                    ) AS countPending,
                    SUM(
                        CASE WHEN
                            EXISTS (
                                SELECT 1
                                FROM WorkflowTask wt
                                INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                WHERE wt.rootId = grh.id
                                    AND wi.involveType = 'user'
                                    AND wi.role = 'responsible'
                                    AND wi.involveId = :uid
                                    AND wt.status IN (2, 3)
                            )
                        THEN 1 ELSE 0 END
                    ) AS countApproved,
                    SUM(
                        CASE WHEN grh.createBy = :uid THEN 1 ELSE 0 END
                    ) AS countRequest
                FROM GrHeader grh
                WHERE grh.companyId = :cid
                AND (
                    (grh.id in (
                        SELECT grt.headerId
                        FROM GrTransaction grt
                        WHERE grt.companyId = :cid
                            AND grt.refHeaderCode IN (
                                SELECT poh.code
                                FROM PoHeader poh
                                WHERE poh.companyId = :cid
                                    AND (poh.purGroupId IN (
                                        SELECT i.entityId
                                        FROM Involve i
                                        JOIN PurGroup pg ON pg.id = i.entityId
                                        WHERE i.companyId = :cid
                                            AND i.entity = 'PurGroup'
                                            AND i.involveId = :uid
                                            AND (
                                                i.role = 'admin'
                                                OR (
                                                    i.role = 'member'
                                                    AND (
                                                        (pg.permission = 'READ_ONLY' AND poh.createBy = :uid)
                                                        OR (pg.permission = 'READ_GROUP')
                                                    )
                                                )
                                            )
                                        )
                                        OR (poh.createBy = :uid AND poh.companyId = :cid)
                                    )
                                )
                        )
                    )
                    OR (grh.createBy = :uid)
                    OR EXISTS (
                        SELECT 1
                        FROM WorkflowTask wt
                        INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                        WHERE wt.rootId = grh.id
                            AND wi.involveType = 'user'
                            AND wi.role = 'responsible'
                            AND wi.involveId = :uid
                    )
                )
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    Optional<GrHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<GrHeader> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrHeader> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<GrHeader> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    @Query("""
            SELECT DISTINCT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver
            )
            FROM GrHeader grh
            JOIN GrTransaction grt ON grt.headerId = grh.id
            WHERE grh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(grh.code, ''), COALESCE(grh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' IN :ignoreTransTypes OR grh.transType NOT IN :ignoreTransTypes)
              AND (-1 = :status OR grh.status = :status)
            ORDER BY grh.createDate DESC
            """)
    Stream<GrHeaderDTO> getList(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("ignoreTransTypes") Set<String> ignoreTransTypes,
            @Param("status") Integer status
    );

    @Query("""
                SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                    grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                    grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                    grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                    grh.expiredDate, grh.closeDate, grh.requestStatus,
                    grh.totalAmount, grh.description, grh.responsibleId,
                    grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                    grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver
                )
                FROM GrHeader grh
                WHERE grh.companyId = :cid
                  AND grh.id IN :ids
                  AND (-1 = :status OR grh.status = :status)
                  AND EXISTS (
                      SELECT 1 FROM GrTransaction grt
                      WHERE grt.headerId = grh.id
                  )
                ORDER BY grh.createDate DESC, grh.code DESC
            """)
    Stream<GrHeaderDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status, grh.vendorCode, grh.receiver
            )
            FROM GrHeader grh
            WHERE grh.companyId = :cid
                AND (grh.id = :id)
            """)
    Optional<GrHeaderDTO> getById(Long cid, Long id);

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver
            )
            FROM GrHeader grh
            WHERE grh.companyId = :cid
                AND (grh.code = :code)
            """)
    Optional<GrHeaderDTO> getByCode(Long cid, String code);

    @Query("""
            SELECT NEW com.xdp.po.dto.GrHeaderDTO(
                grh.id, grh.code, grh.name, grh.type, grh.contractNo, grh.refCode, grh.refType,
                grh.transCode, grh.transType, grh.transDate, grh.period, grh.transaction,
                grh.currency, grh.exchangeType, grh.exchangeRate, grh.exchangeEffectDate, grh.documentDate,
                grh.expiredDate, grh.closeDate, grh.requestStatus,
                grh.totalAmount, grh.description, grh.responsibleId,
                grh.companyId, grh.createDate, grh.createBy, grh.modifiedDate,
                grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver
            )
            FROM GrHeader grh
            WHERE grh.companyId = :cid
                AND (grh.code IN :codes)
                AND (grh.status IN (1, 2, 5))
            """)
    Stream<GrHeaderDTO> getByCodes(Long cid, Set<String> codes);

    @Transactional
    @Modifying
    @Query("""
            UPDATE GrHeader grh
            SET
                grh.requestStatus = 'close',
                grh.closeDate = :closeDate
            WHERE grh.companyId = :cid
                AND grh.code IN :closeHeaderCodes
            """)
    int updateRequestStatusClose(
            @Param("cid") Long cid,
            @Param("closeHeaderCodes") Set<String> closeHeaderCodes,
            @Param("closeDate") Instant closeDate
    );

    List<GrHeader> findByCompanyIdAndTransactionAndRefCodeIn(Long cid, String transaction, List<String> refCodes);

    List<GrHeader> findByCompanyIdAndTransaction(Long cid, String transaction);

    @Query("""
            SELECT grh
            FROM GrHeader grh
            WHERE grh.companyId = :cid
              AND grh.transaction = :transaction
              AND grh.transDate >= COALESCE(:fromDate, grh.transDate)
              AND grh.transDate <= COALESCE(:toDate, grh.transDate)
              AND (-1 IN :statuses OR grh.status IN :statuses)
              AND ('#' IN :types OR grh.type IN :types)
              AND ('#' IN :vendorCodes OR grh.vendorCode IN :vendorCodes)
              AND ('#' IN :currencyCodes OR grh.currency IN :currencyCodes)
            ORDER BY grh.documentDate DESC
            """)
    List<GrHeader> searchForInventoryReceiptReport(
            @Param("cid") Long cid,
            @Param("transaction") String transaction,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("statuses") Set<Integer> statuses,
            @Param("types") Set<String> types,
            @Param("vendorCodes") Set<String> vendorCodes,
            @Param("currencyCodes") Set<String> currencyCodes
    );

    @Query(
            value = """
                    SELECT NEW com.xdp.po.dto.InventoryReceiptReportRowDTO(
                        grh.transDate, grh.documentDate, grh.code, grh.status, grh.transCode, grh.currency, grh.exchangeRate,
                        poh.supplier, poh.code, pot.refHeaderCode,
                        grt.itemCode, grt.itemName, grt.warehouseCode, grt.unit,
                        grt.quantity, grt.unitCost, grt.totalAmount,
                        grt.discountPercent, grt.discount, grt.finalUnitCost, grt.taxAmount, grt.totalAmountAfterTax,
                        grh.receiver
                    )
                    FROM GrHeader grh
                    JOIN GrTransaction grt ON grt.headerId = grh.id AND grt.companyId = grh.companyId
                    JOIN PoTransaction pot ON pot.id = grt.refId AND pot.companyId = grh.companyId
                    JOIN PoHeader poh ON poh.id = pot.headerId AND poh.companyId = grh.companyId
                    WHERE grh.companyId = :cid
                      AND grh.transaction = 'GR'
                      AND grh.transDate >= COALESCE(:fromDate, grh.transDate)
                      AND grh.transDate <= COALESCE(:toDate, grh.transDate)
                      AND (-1 IN :statuses OR grh.status IN :statuses)
                      AND ('#' IN :types OR grh.type IN :types)
                      AND ('#' IN :vendorCodes OR grh.vendorCode IN :vendorCodes)
                      AND ('#' IN :currencyCodes OR grh.currency IN :currencyCodes)
                      AND ('#' IN :itemCodes OR grt.itemCode IN :itemCodes)
                      AND ('#' IN :warehouseCodes OR grt.warehouseCode IN :warehouseCodes)
                    ORDER BY grh.documentDate DESC , grh.code ASC
                    """,
            countQuery = """
                    SELECT COUNT(grt.id)
                    FROM GrHeader grh
                    JOIN GrTransaction grt ON grt.headerId = grh.id AND grt.companyId = grh.companyId
                    JOIN PoTransaction pot ON pot.id = grt.refId AND pot.companyId = grh.companyId
                    JOIN PoHeader poh ON poh.id = pot.headerId AND poh.companyId = grh.companyId
                    WHERE grh.companyId = :cid
                      AND grh.transaction = 'GR'
                      AND grh.transDate >= COALESCE(:fromDate, grh.transDate)
                      AND grh.transDate <= COALESCE(:toDate, grh.transDate)
                      AND (-1 IN :statuses OR grh.status IN :statuses)
                      AND ('#' IN :types OR grh.type IN :types)
                      AND ('#' IN :vendorCodes OR grh.vendorCode IN :vendorCodes)
                      AND ('#' IN :currencyCodes OR grh.currency IN :currencyCodes)
                      AND ('#' IN :itemCodes OR grt.itemCode IN :itemCodes)
                      AND ('#' IN :warehouseCodes OR grt.warehouseCode IN :warehouseCodes)
                    """
    )
    Page<InventoryReceiptReportRowDTO> searchInventoryReceiptReportRows(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("statuses") Set<Integer> statuses,
            @Param("types") Set<String> types,
            @Param("vendorCodes") Set<String> vendorCodes,
            @Param("currencyCodes") Set<String> currencyCodes,
            @Param("itemCodes") Set<String> itemCodes,
            @Param("warehouseCodes") Set<String> warehouseCodes,
            Pageable pageable
    );
    @Transactional
    @Modifying
    @Query(
            value = """
                    WITH transaction_summary AS (
                        SELECT
                            header_id,
                            SUM(total_amount) AS sum_total_amount
                        FROM {h-schema}gr_transaction
                        WHERE company_id = :cid
                            AND header_id IN (:headerIds)
                        GROUP BY header_id
                    )
                    UPDATE {h-schema}gr_header h
                    SET total_amount = t.sum_total_amount
                    FROM transaction_summary t
                    WHERE h.id = t.header_id
                      and h.company_id = :cid
                      AND h.id IN (:headerIds)
                    """,
            nativeQuery = true
    )
    void updateTotalAmount(@Param("cid") Long cid, @Param("headerIds") Set<Long> headerIds);

}
