package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.InventoryReceiptReportRowDTO;
import com.xdp.po.dto.projection.GrHeaderProjection;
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
            SELECT h FROM GrHeader h
            WHERE h.companyId = :cid AND h.status = :status
              AND h.transType <> 'GI-RET'
              AND (:keyword = '' OR LOWER(h.code) LIKE CONCAT('%', LOWER(:keyword), '%'))
              AND (:siteId = -1 OR EXISTS (
                  SELECT t.id FROM GrTransaction t WHERE t.companyId = :cid
                    AND t.headerId = h.id AND t.siteId = :siteId))
            ORDER BY h.id
            """)
    Page<GrHeader> inventoryReferences(@Param("cid") Long cid, @Param("status") Integer status,
                                        @Param("keyword") String keyword, @Param("siteId") Long siteId,
                                        Pageable pageable);

    @Modifying
    @Query("UPDATE GrHeader h SET h.inventorySynced = :synced WHERE h.companyId = :cid AND h.code = :code")
    int updateInventorySynced(@Param("cid") Long companyId, @Param("code") String code,
                              @Param("synced") boolean synced);

    @Query(
            value = """
                    SELECT
                        grh.id                    AS id,
                        grh.code                  AS code,
                        grh.name                  AS name,
                        grh.type                  AS type,
                        grh.contract_no           AS contractNo,
                        grh.ref_code              AS refCode,
                        grh.ref_type              AS refType,
                        grh.trans_code            AS transCode,
                        grh.trans_type            AS transType,
                        grh.trans_date            AS transDate,
                        grh.period                AS period,
                        grh.transaction           AS transaction,
                        grh.currency              AS currency,
                        grh.exchange_type         AS exchangeType,
                        grh.exchange_rate         AS exchangeRate,
                        grh.exchange_effect_date  AS exchangeEffectDate,
                        grh.document_date         AS documentDate,
                        grh.expired_date          AS expiredDate,
                        grh.close_date            AS closeDate,
                        grh.request_status        AS requestStatus,
                        grh.total_amount          AS totalAmount,
                        grh.description           AS description,
                        grh.responsible_id        AS responsibleId,
                        grh.company_id            AS companyId,
                        grh.create_date           AS createDate,
                        grh.create_by             AS createBy,
                        grh.modified_date         AS modifiedDate,
                        grh.update_by             AS updateBy,
                        grh.version               AS version,
                        grh.status                AS status,
                        grh.vendor_code           AS vendorCode,
                        grh.receiver              AS receiver, grh.sync_auto AS syncAuto, grh.inventory_synced AS inventorySynced
                    FROM {h-schema}gr_header grh
                    WHERE grh.company_id = :cid
                      AND (
                            LOWER(COALESCE(grh.code, '') || COALESCE(grh.trans_code, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                       AND ('#' IN (:transCodes) OR grh.trans_code IN (:transCodes))
                       AND (grh.create_date >= COALESCE(:fromDate, grh.create_date))
                       AND (grh.create_date <= COALESCE(:toDate, grh.create_date))
                       AND (grh.document_date >= COALESCE(:fromDocumentDate, grh.document_date))
                       AND (grh.document_date <= COALESCE(:toDocumentDate, grh.document_date))
                       AND ('#' IN (:creators) OR grh.create_by IN (:creators))
                       AND (-1 IN (:statuses) OR grh.status IN (:statuses))
                       AND ('#' = :requestStatus OR grh.request_status = :requestStatus)
                       AND ('#' IN (:grHeaderCodes) OR grh.code IN (:grHeaderCodes))
                       AND (
                            :statusWork = -1
                            OR (:statusWork = 0 AND grh.create_by = :uid)
                            OR (
                                :statusWork IN (1, 2)
                                AND (
                                    EXISTS (
                                        SELECT 1
                                        FROM {h-schema}workflow_task wt
                                        INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                        WHERE wt.root_id = grh.id
                                            AND wi.involve_type = 'user'
                                            AND wi.role = 'responsible'
                                            AND wi.involve_id = :uid
                                            AND (
                                                (:statusWork = 1 AND wt.status IN (0, 1))
                                                OR (:statusWork = 2 AND wt.status IN (2, 3))
                                            )
                                    )
                                    OR EXISTS (
                                        SELECT 1
                                        FROM {h-schema}workflow_task wt
                                        INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                        INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                        WHERE wt.root_id = grh.id
                                            AND wi.involve_type = 'group'
                                            AND wi.role = 'responsible'
                                            AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                            AND (
                                                (:statusWork = 1 AND wt.status IN (0, 1))
                                                OR (:statusWork = 2 AND wt.status IN (2, 3))
                                            )
                                    )
                                )
                            )
                       )
                    ORDER BY grh.create_date DESC
                    """,
            countQuery = """
                    SELECT COUNT(grh.id)
                    FROM {h-schema}gr_header grh
                    WHERE grh.company_id = :cid
                      AND (
                            LOWER(COALESCE(grh.code, '') || COALESCE(grh.trans_code, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                       AND ('#' IN (:transCodes) OR grh.trans_code IN (:transCodes))
                       AND (grh.create_date >= COALESCE(:fromDate, grh.create_date))
                       AND (grh.create_date <= COALESCE(:toDate, grh.create_date))
                       AND (grh.document_date >= COALESCE(:fromDocumentDate, grh.document_date))
                       AND (grh.document_date <= COALESCE(:toDocumentDate, grh.document_date))
                       AND ('#' IN (:creators) OR grh.create_by IN (:creators))
                       AND (-1 IN (:statuses) OR grh.status IN (:statuses))
                       AND ('#' = :requestStatus OR grh.request_status = :requestStatus)
                       AND ('#' IN (:grHeaderCodes) OR grh.code IN (:grHeaderCodes))
                       AND (
                            :statusWork = -1
                            OR (:statusWork = 0 AND grh.create_by = :uid)
                            OR (
                                :statusWork IN (1, 2)
                                AND (
                                    EXISTS (
                                        SELECT 1
                                        FROM {h-schema}workflow_task wt
                                        INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                        WHERE wt.root_id = grh.id
                                            AND wi.involve_type = 'user'
                                            AND wi.role = 'responsible'
                                            AND wi.involve_id = :uid
                                            AND (
                                                (:statusWork = 1 AND wt.status IN (0, 1))
                                                OR (:statusWork = 2 AND wt.status IN (2, 3))
                                            )
                                    )
                                    OR EXISTS (
                                        SELECT 1
                                        FROM {h-schema}workflow_task wt
                                        INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                        INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                        WHERE wt.root_id = grh.id
                                            AND wi.involve_type = 'group'
                                            AND wi.role = 'responsible'
                                            AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                            AND (
                                                (:statusWork = 1 AND wt.status IN (0, 1))
                                                OR (:statusWork = 2 AND wt.status IN (2, 3))
                                            )
                                    )
                                )
                            )
                       )
                    """,
            nativeQuery = true
    )
    Page<GrHeaderProjection> searchWithTask(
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
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
            @Param("statusWork") Integer statusWork,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT
                        grh.id                    AS id,
                        grh.code                  AS code,
                        grh.name                  AS name,
                        grh.type                  AS type,
                        grh.contract_no           AS contractNo,
                        grh.ref_code              AS refCode,
                        grh.ref_type              AS refType,
                        grh.trans_code            AS transCode,
                        grh.trans_type            AS transType,
                        grh.trans_date            AS transDate,
                        grh.period                AS period,
                        grh.transaction           AS transaction,
                        grh.currency              AS currency,
                        grh.exchange_type         AS exchangeType,
                        grh.exchange_rate         AS exchangeRate,
                        grh.exchange_effect_date  AS exchangeEffectDate,
                        grh.document_date         AS documentDate,
                        grh.expired_date          AS expiredDate,
                        grh.close_date            AS closeDate,
                        grh.request_status        AS requestStatus,
                        grh.total_amount          AS totalAmount,
                        grh.description           AS description,
                        grh.responsible_id        AS responsibleId,
                        grh.company_id            AS companyId,
                        grh.create_date           AS createDate,
                        grh.create_by             AS createBy,
                        grh.modified_date         AS modifiedDate,
                        grh.update_by             AS updateBy,
                        grh.version               AS version,
                        grh.status                AS status,
                        grh.vendor_code           AS vendorCode,
                        grh.receiver              AS receiver, grh.sync_auto AS syncAuto, grh.inventory_synced AS inventorySynced
                    FROM {h-schema}gr_header grh
                    WHERE grh.company_id = :cid
                        AND (
                            LOWER(COALESCE(grh.code, '') || COALESCE(grh.trans_code, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                        AND ('#' IN (:transCodes) OR grh.trans_code IN (:transCodes))
                        AND (grh.create_date >= COALESCE(:fromDate, grh.create_date))
                        AND (grh.create_date <= COALESCE(:toDate, grh.create_date))
                        AND (grh.document_date >= COALESCE(:fromDocumentDate, grh.document_date))
                        AND (grh.document_date <= COALESCE(:toDocumentDate, grh.document_date))
                        AND ('#' IN (:creators) OR grh.create_by IN (:creators))
                        AND (-1 IN (:statuses) OR grh.status IN (:statuses))
                        AND ('#' = :requestStatus OR grh.request_status = :requestStatus)
                        AND ('#' IN (:grHeaderCodes) OR grh.code IN (:grHeaderCodes))
                        AND (
                            (grh.id IN (
                                SELECT grt.header_id
                                FROM {h-schema}gr_transaction grt
                                LEFT JOIN {h-schema}gr_transaction orig_grt 
                                    ON grt.ref_id = orig_grt.id 
                                    AND orig_grt.company_id = :cid
                                WHERE grt.company_id = :cid
                                    AND (
                                        -- Trường hợp 1: Phiếu nhập thông thường (khớp trực tiếp po_header.code qua grt.ref_header_code)
                                        grt.ref_header_code IN (
                                            SELECT poh.code
                                            FROM {h-schema}po_header poh
                                            WHERE poh.company_id = :cid
                                                AND (poh.pur_group_id IN (
                                                    SELECT i.entity_id
                                                    FROM {h-schema}involve i
                                                    JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                    WHERE i.company_id = :cid
                                                        AND i.entity = 'PurGroup'
                                                        AND i.involve_id = :uid
                                                        AND (
                                                            i.role = 'admin'
                                                            OR (
                                                                i.role = 'member'
                                                                AND (
                                                                    (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                    OR (pg.permission = 'READ_GROUP')
                                                                )
                                                            )
                                                        )
                                                    )
                                                    OR (poh.create_by = :uid AND poh.company_id = :cid)
                                                )
                                        )
                                        -- Trường hợp 2: Phiếu hủy (khớp po_header.code qua orig_grt.ref_header_code của transaction gốc)
                                        OR orig_grt.ref_header_code IN (
                                            SELECT poh.code
                                            FROM {h-schema}po_header poh
                                            WHERE poh.company_id = :cid
                                                AND (poh.pur_group_id IN (
                                                    SELECT i.entity_id
                                                    FROM {h-schema}involve i
                                                    JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                    WHERE i.company_id = :cid
                                                        AND i.entity = 'PurGroup'
                                                        AND i.involve_id = :uid
                                                        AND (
                                                            i.role = 'admin'
                                                            OR (
                                                                i.role = 'member'
                                                                AND (
                                                                    (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                    OR (pg.permission = 'READ_GROUP')
                                                                )
                                                            )
                                                        )
                                                    )
                                                    OR (poh.create_by = :uid AND poh.company_id = :cid)
                                                )
                                        )
                                    )
                                )
                            )
                            OR (grh.create_by = :uid)
                            OR (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involve_id = :uid
                                )
                                OR EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'group'
                                        AND wi.role = 'responsible'
                                        AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                )
                            )
                        )
                    ORDER BY grh.create_date DESC
                    """,
            countQuery = """
                    SELECT COUNT(grh.id)
                    FROM {h-schema}gr_header grh
                    WHERE grh.company_id = :cid
                        AND (
                            LOWER(COALESCE(grh.code, '') || COALESCE(grh.trans_code, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                        AND ('#' IN (:transCodes) OR grh.trans_code IN (:transCodes))
                        AND (grh.create_date >= COALESCE(:fromDate, grh.create_date))
                        AND (grh.create_date <= COALESCE(:toDate, grh.create_date))
                        AND (grh.document_date >= COALESCE(:fromDocumentDate, grh.document_date))
                        AND (grh.document_date <= COALESCE(:toDocumentDate, grh.document_date))
                        AND ('#' IN (:creators) OR grh.create_by IN (:creators))
                        AND (-1 IN (:statuses) OR grh.status IN (:statuses))
                        AND ('#' = :requestStatus OR grh.request_status = :requestStatus)
                        AND ('#' IN (:grHeaderCodes) OR grh.code IN (:grHeaderCodes))
                        AND (
                            (grh.id IN (
                                SELECT grt.header_id
                                FROM {h-schema}gr_transaction grt
                                LEFT JOIN {h-schema}gr_transaction orig_grt 
                                    ON grt.ref_id = orig_grt.id 
                                    AND orig_grt.company_id = :cid
                                WHERE grt.company_id = :cid
                                    AND (
                                        grt.ref_header_code IN (
                                            SELECT poh.code
                                            FROM {h-schema}po_header poh
                                            WHERE poh.company_id = :cid
                                                AND (poh.pur_group_id IN (
                                                    SELECT i.entity_id
                                                    FROM {h-schema}involve i
                                                    JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                    WHERE i.company_id = :cid
                                                        AND i.entity = 'PurGroup'
                                                        AND i.involve_id = :uid
                                                        AND (
                                                            i.role = 'admin'
                                                            OR (
                                                                i.role = 'member'
                                                                AND (
                                                                    (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                    OR (pg.permission = 'READ_GROUP')
                                                                )
                                                            )
                                                        )
                                                    )
                                                    OR (poh.create_by = :uid AND poh.company_id = :cid)
                                                )
                                        )
                                        OR orig_grt.ref_header_code IN (
                                            SELECT poh.code
                                            FROM {h-schema}po_header poh
                                            WHERE poh.company_id = :cid
                                                AND (poh.pur_group_id IN (
                                                    SELECT i.entity_id
                                                    FROM {h-schema}involve i
                                                    JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                    WHERE i.company_id = :cid
                                                        AND i.entity = 'PurGroup'
                                                        AND i.involve_id = :uid
                                                        AND (
                                                            i.role = 'admin'
                                                            OR (
                                                                i.role = 'member'
                                                                AND (
                                                                    (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                    OR (pg.permission = 'READ_GROUP')
                                                                )
                                                            )
                                                        )
                                                    )
                                                    OR (poh.create_by = :uid AND poh.company_id = :cid)
                                                )
                                        )
                                    )
                                )
                            )
                            OR (grh.create_by = :uid)
                            OR (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involve_id = :uid
                                )
                                OR EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'group'
                                        AND wi.role = 'responsible'
                                        AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                )
                            )
                        )
                    """,
            nativeQuery = true
    )
    Page<GrHeaderProjection> searchAll(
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
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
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
                    grh.updateBy, grh.version, grh.status, grh.vendorCode, grh.receiver, grh.syncAuto, grh.inventorySynced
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

    @Query(
            value = """
                    SELECT
                        grh.id                    AS id,
                        grh.code                  AS code,
                        grh.name                  AS name,
                        grh.type                  AS type,
                        grh.contract_no           AS contractNo,
                        grh.ref_code              AS refCode,
                        grh.ref_type              AS refType,
                        grh.trans_code            AS transCode,
                        grh.trans_type            AS transType,
                        grh.trans_date            AS transDate,
                        grh.period                AS period,
                        grh.transaction           AS transaction,
                        grh.currency              AS currency,
                        grh.exchange_type         AS exchangeType,
                        grh.exchange_rate         AS exchangeRate,
                        grh.exchange_effect_date  AS exchangeEffectDate,
                        grh.document_date         AS documentDate,
                        grh.expired_date          AS expiredDate,
                        grh.close_date            AS closeDate,
                        grh.request_status        AS requestStatus,
                        grh.total_amount          AS totalAmount,
                        grh.description           AS description,
                        grh.responsible_id        AS responsibleId,
                        grh.company_id            AS companyId,
                        grh.create_date           AS createDate,
                        grh.create_by             AS createBy,
                        grh.modified_date         AS modifiedDate,
                        grh.update_by             AS updateBy,
                        grh.version               AS version,
                        grh.status                AS status,
                        grh.vendor_code           AS vendorCode,
                        grh.receiver              AS receiver, grh.sync_auto AS syncAuto, grh.inventory_synced AS inventorySynced
                    FROM {h-schema}gr_header grh
                    WHERE grh.company_id = :cid
                        AND (
                            LOWER(COALESCE(grh.code, '') || COALESCE(grh.trans_code, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                        AND ('#' IN (:transCodes) OR grh.trans_code IN (:transCodes))
                        AND (grh.create_date >= COALESCE(:fromDate, grh.create_date))
                        AND (grh.create_date <= COALESCE(:toDate, grh.create_date))
                        AND (grh.document_date >= COALESCE(:fromDocumentDate, grh.document_date))
                        AND (grh.document_date <= COALESCE(:toDocumentDate, grh.document_date))
                        AND ('#' IN (:creators) OR grh.create_by IN (:creators))
                        AND (-1 IN (:statuses) OR grh.status IN (:statuses))
                        AND ('#' = :requestStatus OR grh.request_status = :requestStatus)
                        AND ('#' IN (:grHeaderCodes) OR grh.code IN (:grHeaderCodes))
                        AND (
                            (grh.id IN (
                                SELECT grt.header_id
                                FROM {h-schema}gr_transaction grt
                                LEFT JOIN {h-schema}gr_transaction orig_grt 
                                    ON grt.ref_id = orig_grt.id 
                                    AND orig_grt.company_id = :cid
                                WHERE grt.company_id = :cid
                                    AND (
                                        grt.ref_header_code IN (
                                            SELECT poh.code
                                            FROM {h-schema}po_header poh
                                            WHERE poh.company_id = :cid
                                                AND (poh.pur_group_id IN (
                                                    SELECT i.entity_id
                                                    FROM {h-schema}involve i
                                                    JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                    WHERE i.company_id = :cid
                                                        AND i.entity = 'PurGroup'
                                                        AND i.involve_id = :uid
                                                        AND (
                                                            i.role = 'admin'
                                                            OR (
                                                                i.role = 'member'
                                                                AND (
                                                                    (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                    OR (pg.permission = 'READ_GROUP')
                                                                )
                                                            )
                                                        )
                                                    )
                                                    OR (poh.create_by = :uid AND poh.company_id = :cid)
                                                )
                                        )
                                        OR orig_grt.ref_header_code IN (
                                            SELECT poh.code
                                            FROM {h-schema}po_header poh
                                            WHERE poh.company_id = :cid
                                                AND (poh.pur_group_id IN (
                                                    SELECT i.entity_id
                                                    FROM {h-schema}involve i
                                                    JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                    WHERE i.company_id = :cid
                                                        AND i.entity = 'PurGroup'
                                                        AND i.involve_id = :uid
                                                        AND (
                                                            i.role = 'admin'
                                                            OR (
                                                                i.role = 'member'
                                                                AND (
                                                                    (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                    OR (pg.permission = 'READ_GROUP')
                                                                )
                                                            )
                                                        )
                                                    )
                                                    OR (poh.create_by = :uid AND poh.company_id = :cid)
                                                )
                                        )
                                    )
                                )
                            )
                            OR (grh.create_by = :uid)
                            OR (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involve_id = :uid
                                )
                                OR EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'group'
                                        AND wi.role = 'responsible'
                                        AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                )
                            )
                        )
                    ORDER BY grh.create_date DESC
                    """,
            nativeQuery = true
    )
    Stream<GrHeaderProjection> listAll(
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
            @Param("grHeaderCodes") Set<String> grHeaderCodes
    );

    @Query(
            value = """
                    SELECT
                        grh.id                    AS id,
                        grh.code                  AS code,
                        grh.name                  AS name,
                        grh.type                  AS type,
                        grh.contract_no           AS contractNo,
                        grh.ref_code              AS refCode,
                        grh.ref_type              AS refType,
                        grh.trans_code            AS transCode,
                        grh.trans_type            AS transType,
                        grh.trans_date            AS transDate,
                        grh.period                AS period,
                        grh.transaction           AS transaction,
                        grh.currency              AS currency,
                        grh.exchange_type         AS exchangeType,
                        grh.exchange_rate         AS exchangeRate,
                        grh.exchange_effect_date  AS exchangeEffectDate,
                        grh.document_date         AS documentDate,
                        grh.expired_date          AS expiredDate,
                        grh.close_date            AS closeDate,
                        grh.request_status        AS requestStatus,
                        grh.total_amount          AS totalAmount,
                        grh.description           AS description,
                        grh.responsible_id        AS responsibleId,
                        grh.company_id            AS companyId,
                        grh.create_date           AS createDate,
                        grh.create_by             AS createBy,
                        grh.modified_date         AS modifiedDate,
                        grh.update_by             AS updateBy,
                        grh.version               AS version,
                        grh.status                AS status,
                        grh.vendor_code           AS vendorCode,
                        grh.receiver              AS receiver, grh.sync_auto AS syncAuto, grh.inventory_synced AS inventorySynced
                    FROM {h-schema}gr_header grh
                    WHERE grh.company_id = :cid
                      AND (
                            LOWER(COALESCE(grh.code, '') || COALESCE(grh.trans_code, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                       AND ('#' IN (:transCodes) OR grh.trans_code IN (:transCodes))
                       AND (grh.create_date >= COALESCE(:fromDate, grh.create_date))
                       AND (grh.create_date <= COALESCE(:toDate, grh.create_date))
                       AND (grh.document_date >= COALESCE(:fromDocumentDate, grh.document_date))
                       AND (grh.document_date <= COALESCE(:toDocumentDate, grh.document_date))
                       AND ('#' IN (:creators) OR grh.create_by IN (:creators))
                       AND (-1 IN (:statuses) OR grh.status IN (:statuses))
                       AND ('#' = :requestStatus OR grh.request_status = :requestStatus)
                       AND ('#' IN (:grHeaderCodes) OR grh.code IN (:grHeaderCodes))
                       AND (
                            :statusWork = -1
                            OR (:statusWork = 0 AND grh.create_by = :uid)
                            OR (
                                :statusWork IN (1, 2)
                                AND (
                                    EXISTS (
                                        SELECT 1
                                        FROM {h-schema}workflow_task wt
                                        INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                        WHERE wt.root_id = grh.id
                                            AND wi.involve_type = 'user'
                                            AND wi.role = 'responsible'
                                            AND wi.involve_id = :uid
                                            AND (
                                                (:statusWork = 1 AND wt.status IN (0, 1))
                                                OR (:statusWork = 2 AND wt.status IN (2, 3))
                                            )
                                    )
                                    OR EXISTS (
                                        SELECT 1
                                        FROM {h-schema}workflow_task wt
                                        INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                        INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                        WHERE wt.root_id = grh.id
                                            AND wi.involve_type = 'group'
                                            AND wi.role = 'responsible'
                                            AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                            AND (
                                                (:statusWork = 1 AND wt.status IN (0, 1))
                                                OR (:statusWork = 2 AND wt.status IN (2, 3))
                                            )
                                    )
                                )
                            )
                       )
                    ORDER BY grh.create_date DESC
                    """,
            nativeQuery = true
    )
    Stream<GrHeaderProjection> listWithTask(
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
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
            @Param("statusWork") Integer statusWork
    );

    @Query(
            value = """
                    SELECT
                        COUNT(grh.id) AS countAll,
                        COALESCE(SUM(
                            CASE WHEN (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involve_id = :uid
                                        AND wt.status IN (0, 1)
                                )
                                OR EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'group'
                                        AND wi.role = 'responsible'
                                        AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                        AND wt.status IN (0, 1)
                                )
                            ) THEN 1 ELSE 0 END
                        ), 0) AS countPending,
                        COALESCE(SUM(
                            CASE WHEN (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involve_id = :uid
                                        AND wt.status IN (2, 3)
                                )
                                OR EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                    WHERE wt.root_id = grh.id
                                        AND wi.involve_type = 'group'
                                        AND wi.role = 'responsible'
                                        AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                        AND wt.status IN (2, 3)
                                )
                            ) THEN 1 ELSE 0 END
                        ), 0) AS countApproved,
                        COALESCE(SUM(
                            CASE WHEN grh.create_by = :uid THEN 1 ELSE 0 END
                        ), 0) AS countRequest
                
                    FROM {h-schema}gr_header grh
                    WHERE grh.company_id = :cid
                    AND (
                        (grh.id IN (
                            SELECT grt.header_id
                            FROM {h-schema}gr_transaction grt
                            LEFT JOIN {h-schema}gr_transaction orig_grt 
                                ON grt.ref_id = orig_grt.id 
                                AND orig_grt.company_id = :cid
                            WHERE grt.company_id = :cid
                                AND (
                                    grt.ref_header_code IN (
                                        SELECT poh.code
                                        FROM {h-schema}po_header poh
                                        WHERE poh.company_id = :cid
                                            AND (poh.pur_group_id IN (
                                                SELECT i.entity_id
                                                FROM {h-schema}involve i
                                                JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                WHERE i.company_id = :cid
                                                    AND i.entity = 'PurGroup'
                                                    AND i.involve_id = :uid
                                                    AND (
                                                        i.role = 'admin'
                                                        OR (
                                                            i.role = 'member'
                                                            AND (
                                                                (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                OR (pg.permission = 'READ_GROUP')
                                                            )
                                                        )
                                                    )
                                                )
                                                OR (poh.create_by = :uid AND poh.company_id = :cid)
                                            )
                                    )
                                    OR orig_grt.ref_header_code IN (
                                        SELECT poh.code
                                        FROM {h-schema}po_header poh
                                        WHERE poh.company_id = :cid
                                            AND (poh.pur_group_id IN (
                                                SELECT i.entity_id
                                                FROM {h-schema}involve i
                                                JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                                WHERE i.company_id = :cid
                                                    AND i.entity = 'PurGroup'
                                                    AND i.involve_id = :uid
                                                    AND (
                                                        i.role = 'admin'
                                                        OR (
                                                            i.role = 'member'
                                                            AND (
                                                                (pg.permission = 'READ_ONLY' AND poh.create_by = :uid)
                                                                OR (pg.permission = 'READ_GROUP')
                                                            )
                                                        )
                                                    )
                                                )
                                                OR (poh.create_by = :uid AND poh.company_id = :cid)
                                            )
                                    )
                                )
                            )
                        )
                        OR (grh.create_by = :uid)
                        OR (
                            EXISTS (
                                SELECT 1
                                FROM {h-schema}workflow_task wt
                                INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                WHERE wt.root_id = grh.id
                                    AND wi.involve_type = 'user'
                                    AND wi.role = 'responsible'
                                    AND wi.involve_id = :uid
                            )
                            OR EXISTS (
                                SELECT 1
                                FROM {h-schema}workflow_task wt
                                INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                WHERE wt.root_id = grh.id
                                    AND wi.involve_type = 'group'
                                    AND wi.role = 'responsible'
                                    AND array_position(wg.involve_ids, :uid) IS NOT NULL
                            )
                        )
                    )
                    """,
            nativeQuery = true
    )
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    Optional<GrHeader> findByCompanyIdAndCode(Long cid, String code);

    @Query("""
            SELECT DISTINCT NEW com.xdp.po.dto.GrHeaderDTO(
                h.id, h.code, h.name, h.type, h.contractNo, h.refCode, h.refType,
                h.transCode, h.transType, h.transDate, h.period, h.transaction,
                h.currency, h.exchangeType, h.exchangeRate, h.exchangeEffectDate, h.documentDate,
                h.expiredDate, h.closeDate, h.requestStatus, h.totalAmount, h.description, h.responsibleId,
                h.companyId, h.createDate, h.createBy, h.modifiedDate, h.updateBy, h.version, h.status,
                h.vendorCode, h.receiver, h.syncAuto, h.inventorySynced)
            FROM GrHeader h
            JOIN GrTransaction source ON source.headerId = h.id
            WHERE h.companyId = :cid
              AND h.status = 1
              AND h.transType <> 'GI-RET'
              AND (:keyword = '#' OR LOWER(CONCAT(COALESCE(h.code, ''), COALESCE(h.name, '')))
                   LIKE CONCAT('%', LOWER(:keyword), '%'))
              AND ('#' IN :vendors OR h.vendorCode IN :vendors)
              AND source.quantity > COALESCE((
                  SELECT SUM(ret.quantity) FROM GrTransaction ret
                  JOIN GrHeader retHeader ON retHeader.id = ret.headerId
                  WHERE ret.refId = source.id
                    AND retHeader.transType = 'GI-RET'
                    AND retHeader.status <> 4
              ), 0)
            ORDER BY h.documentDate DESC, h.code DESC
            """)
    List<GrHeaderDTO> findAvailableForGiReturn(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("vendors") Set<String> vendors
    );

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
                grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver, grh.syncAuto, grh.inventorySynced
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
                    grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver, grh.syncAuto, grh.inventorySynced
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
                grh.updateBy, grh.version, grh.status, grh.vendorCode, grh.receiver, grh.syncAuto, grh.inventorySynced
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
                grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver, grh.syncAuto, grh.inventorySynced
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
                grh.updateBy, grh.version, grh.status,grh.vendorCode, grh.receiver, grh.syncAuto, grh.inventorySynced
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
              AND grh.transaction IN ('GR', 'GI')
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
                        grt.itemId, null, grt.itemName, grt.warehouseId, null, grt.unit,
                        grt.quantity, grt.unitCost, grt.totalAmount,
                        grt.discountPercent, grt.discount, grt.finalUnitCost, grt.taxAmount, grt.totalAmountAfterTax,
                        grh.receiver, grh.transaction, grt.siteId
                    )
                    FROM GrHeader grh
                    JOIN GrTransaction grt ON grt.headerId = grh.id AND grt.companyId = grh.companyId
                    LEFT JOIN PoTransaction pot ON pot.id = grt.refId AND pot.companyId = grh.companyId
                    LEFT JOIN PoHeader poh ON poh.id = pot.headerId AND poh.companyId = grh.companyId
                    WHERE grh.companyId = :cid
                      AND grh.transaction IN ('GR', 'GI')
                      AND grh.transDate >= COALESCE(:fromDate, grh.transDate)
                      AND grh.transDate <= COALESCE(:toDate, grh.transDate)
                      AND (-1 IN :statuses OR grh.status IN :statuses)
                      AND ('#' IN :types OR grh.type IN :types)
                      AND ('#' IN :vendorCodes OR grh.vendorCode IN :vendorCodes)
                      AND ('#' IN :currencyCodes OR grh.currency IN :currencyCodes)
                      AND (-1 IN :itemIds OR grt.itemId IN :itemIds)
                      AND (-1 IN :warehouseIds OR grt.warehouseId IN :warehouseIds)
                    ORDER BY grh.documentDate DESC , grh.code ASC
                    """,
            countQuery = """
                    SELECT COUNT(grt.id)
                    FROM GrHeader grh
                    JOIN GrTransaction grt ON grt.headerId = grh.id AND grt.companyId = grh.companyId
                    LEFT JOIN PoTransaction pot ON pot.id = grt.refId AND pot.companyId = grh.companyId
                    LEFT JOIN PoHeader poh ON poh.id = pot.headerId AND poh.companyId = grh.companyId
                    WHERE grh.companyId = :cid
                      AND grh.transaction IN ('GR', 'GI')
                      AND grh.transDate >= COALESCE(:fromDate, grh.transDate)
                      AND grh.transDate <= COALESCE(:toDate, grh.transDate)
                      AND (-1 IN :statuses OR grh.status IN :statuses)
                      AND ('#' IN :types OR grh.type IN :types)
                      AND ('#' IN :vendorCodes OR grh.vendorCode IN :vendorCodes)
                      AND ('#' IN :currencyCodes OR grh.currency IN :currencyCodes)
                      AND (-1 IN :itemIds OR grt.itemId IN :itemIds)
                      AND (-1 IN :warehouseIds OR grt.warehouseId IN :warehouseIds)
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
            @Param("itemIds") Set<Long> itemIds,
            @Param("warehouseIds") Set<Long> warehouseIds,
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
