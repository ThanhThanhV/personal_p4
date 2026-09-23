package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.projection.PrHeaderProjection;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.model.PrHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PrHeaderRepo extends BaseRepo<PrHeader, Long> {

    Optional<PrHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<PrHeader> findByCompanyIdAndId(Long cid, Long id);

    @Query("SELECT prh.code FROM PrHeader prh WHERE prh.companyId = :companyId AND prh.code IN :codes")
    List<String> getCode(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    @Query("SELECT prh FROM PrHeader prh WHERE prh.companyId = :companyId AND prh.code IN :codes")
    Stream<PrHeader> getPrHeaderByCodes(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    @Query("""
             SELECT prh
             FROM PrHeader prh
             WHERE prh.companyId = :cid
               AND prh.dueDate IS NOT NULL
               AND FUNCTION('date', prh.dueDate) = FUNCTION('date', :dueDate)
               AND prh.requestStatus <> 'close'
            """)
    Stream<PrHeader> getListByDueDate(
            @Param("cid") Long cid,
            @Param("dueDate") Instant dueDate);

    @Query("""
            SELECT DISTINCT NEW com.xdp.po.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.transCode, prh.transType,
                prh.purchaseType, prh.currency, prh.exchangeRate, prh.exchangeType, prh.referType,
                prh.referNo, prh.contractNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate,
                prh.dueDate, prh.closeDate, prh.paymentTerm, prh.paymentTermDay, prh.requestStatus,
                prh.description, prh.responsibleId,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            INNER JOIN PrTransaction prt ON prt.headerId = prh.id
            LEFT JOIN PoPrAmountUsage u ON u.prDetailId = prt.id AND u.status = 1
            LEFT JOIN PoTransaction pot ON pot.refId = prt.id
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            WHERE prh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(prh.code, ''), COALESCE(prh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND (:remainingStock = false OR (prt.totalAmount - COALESCE(u.amount, 0) > 0))
              AND (-1 = :status OR prh.status = :status)
            """)
            // Da chuyen tu quantity (ref_usage PR-PO) sang amount (po_pr_amount_usage). Logic cu:
            // LEFT JOIN RefUsage ru ON ru.sourceTransId = prt.id AND ru.sourceType = 'PR'
            // AND (:remainingStock = false OR (prt.quantity - COALESCE(ru.quantity, 0) > 0))
    Stream<PrHeaderDTO> getList(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("supplier") String supplier,
            @Param("status") Integer status,
            @Param("remainingStock") boolean remainingStock
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.transCode, prh.transType,
                prh.purchaseType, prh.currency, prh.exchangeRate, prh.exchangeType, prh.referType,
                prh.referNo, prh.contractNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate,
                prh.dueDate, prh.closeDate, prh.paymentTerm, prh.paymentTermDay, prh.requestStatus,
                prh.description, prh.responsibleId,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.id = (:id)
            """)
    Optional<PrHeaderDTO> getById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.transCode, prh.transType,
                prh.purchaseType, prh.currency, prh.exchangeRate, prh.exchangeType, prh.referType,
                prh.referNo, prh.contractNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate,
                prh.dueDate, prh.closeDate, prh.paymentTerm, prh.paymentTermDay, prh.requestStatus,
                prh.description, prh.responsibleId,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.code = (:code)
            """)
    Optional<PrHeaderDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.transCode, prh.transType,
                prh.purchaseType, prh.currency, prh.exchangeRate, prh.exchangeType, prh.referType,
                prh.referNo, prh.contractNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate,
                prh.dueDate, prh.closeDate, prh.paymentTerm, prh.paymentTermDay, prh.requestStatus,
                prh.description, prh.responsibleId,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.id IN (:ids)
            """)
    Stream<PrHeaderDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.transCode, prh.transType,
                prh.purchaseType, prh.currency, prh.exchangeRate, prh.exchangeType, prh.referType,
                prh.referNo, prh.contractNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate,
                prh.dueDate, prh.closeDate, prh.paymentTerm, prh.paymentTermDay, prh.requestStatus,
                prh.description, prh.responsibleId,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.code IN (:codes)
            """)
    Stream<PrHeaderDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query(
            value = """
                    SELECT
                        prh.id,
                        prh.code,
                        prh.name,
                        prh.type,
                        prh.trans_code,
                        prh.trans_type,
                        prh.purchase_type AS purchaseType,
                        prh.currency,
                        prh.exchange_rate,
                        prh.exchange_type,
                        prh.refer_type,
                        prh.refer_no,
                        prh.contract_no,
                        prh.exchange_effect_date,
                        prh.total_amount,
                        prh.base_amount,
                        prh.request_date,
                        prh.requester,
                        prh.org_id,
                        prh.emp_id,
                        prh.promise_date,
                        prh.due_date,
                        prh.close_date,
                        prh.payment_term,
                        prh.payment_term_day,
                        prh.request_status,
                        prh.description,
                        prh.responsible_id,
                        prh.company_id,
                        prh.create_date,
                        prh.create_by,
                        prh.modified_date,
                        prh.update_by,
                        prh.version,
                        prh.status
                    FROM {h-schema}pr_header prh
                    WHERE prh.company_id = :cid
                    AND (
                        LOWER(CONCAT(COALESCE(prh.code, ''), COALESCE(prh.name, '')))
                        LIKE CONCAT('%', LOWER(:keyword), '%')
                        OR :keyword = '#'
                    )
                    AND ('#' IN :types OR prh.type IN :types)
                    AND (prh.request_date >= COALESCE(:fromRequestDate, prh.request_date))
                    AND (prh.request_date <= COALESCE(:toRequestDate, prh.request_date))
                    AND prh.status = 1
                    AND (prh.request_status IS NULL OR prh.request_status <> 'close')
                    AND (
                        :remainingStock = FALSE
                        OR EXISTS (
                            /* Da chuyen tu quantity (ref_usage PR-PO) sang amount (po_pr_amount_usage).
                               po_pr_amount_usage da tinh ca PO nhap (khong can cong bu draft_quantity
                               nhu truoc, vi ban ghi duoc tao ngay khi luu du la nhap hay da duyet). */
                            SELECT 1
                            FROM {h-schema}pr_transaction prt
                            LEFT JOIN (
                                SELECT u.pr_detail_id, SUM(u.amount) used_amount
                                FROM {h-schema}po_pr_amount_usage u
                                WHERE u.status = 1
                                GROUP BY u.pr_detail_id
                            ) u ON u.pr_detail_id = prt.id
                            WHERE prt.header_id = prh.id
                              AND (prt.total_amount - COALESCE(u.used_amount, 0)) > 0
                        )
                        /* Logic cu theo quantity (ref_usage PR-PO) - giu lai de doi chieu neu can rollback:
                        OR EXISTS (
                            SELECT 1
                            FROM {h-schema}pr_transaction prt
                            LEFT JOIN (
                                SELECT pot.ref_id, SUM(pot.quantity) draft_quantity
                                FROM {h-schema}po_transaction pot
                                JOIN {h-schema}po_header poh ON poh.id = pot.header_id
                                WHERE pot.company_id = :cid
                                  AND poh.status = 5
                                GROUP BY pot.ref_id
                            ) g ON g.ref_id = prt.id
                            LEFT JOIN (
                                SELECT ru.source_trans_id, SUM(ru.quantity) used_quantity
                                FROM {h-schema}ref_usage ru
                                WHERE ru.source_type = 'PR'
                                  AND ru.target_type = 'PO'
                                GROUP BY ru.source_trans_id
                            ) r ON r.source_trans_id = prt.id
                            WHERE prt.header_id = prh.id
                              AND (prt.quantity - COALESCE(g.draft_quantity, 0) - COALESCE(r.used_quantity, 0)) > 0
                        )
                        */
                    )
                    /* Phan quyen */
                    AND (
                        /* Bộ phận tự thực hiện */
                        (
                            prh.purchase_type = 'decentralized'
                            AND (
                                /* Phan quyen theo group */
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}involve iv
                                    JOIN {h-schema}pur_group pg
                                      ON pg.id = iv.entity_id
                                    JOIN {h-schema}pur_org po
                                      ON po.id = ANY(pg.orgs)
                                    WHERE iv.company_id = :cid
                                      AND iv.involve_id = :uid
                                      AND iv.entity = 'PurGroup'
                                      AND pg.status = 1
                                      AND (:purGroupId = -1 OR pg.id = :purGroupId)
                                      AND (:purOrgId = -1 OR po.id = :purOrgId)
                                      AND 'decentralized' = ANY(pg.purchase_types)
                                      AND (
                                            iv.role = 'admin'
                                            OR (
                                                iv.role = 'member'
                                                AND (
                                                    (pg.permission = 'READ_ONLY' AND prh.create_by = :uid)
                                                    OR pg.permission = 'READ_GROUP'
                                                 )
                                            )
                                      )
                                      AND prh.org_id = ANY(po.orgs)
                                )
                                OR (
                                    prh.create_by = :uid 
                                    AND :purGroupId = -1
                                    AND (
                                        :purOrgId = -1 
                                        OR EXISTS (
                                            SELECT 1
                                            FROM {h-schema}pur_org po_own
                                            WHERE po_own.id = :purOrgId
                                              AND prh.org_id = ANY(po_own.orgs)
                                        )
                                    )
                                )
                            )
                        )
                    
                        OR
                    
                        /* Mua sắm tập trung */
                        (
                            prh.purchase_type = 'centralized'
                            /* Nhóm phải có hình thức mua sắm tập trung và lọc theo org của Group */
                            AND EXISTS (
                                SELECT 1
                                FROM {h-schema}involve iv2
                                JOIN {h-schema}pur_group pg2
                                  ON pg2.id = iv2.entity_id
                                JOIN {h-schema}pur_org po2
                                  ON po2.id = ANY(pg2.orgs)
                                WHERE iv2.company_id = :cid
                                  AND iv2.involve_id = :uid
                                  AND iv2.entity = 'PurGroup'
                                  AND pg2.status = 1
                                  AND (:purGroupId = -1 OR pg2.id = :purGroupId)
                                  AND (:purOrgId = -1 OR po2.id = :purOrgId)
                                  AND 'centralized' = ANY(pg2.purchase_types)
                                  AND prh.org_id = ANY(po2.orgs)
                            )
                        )
                    )
                    
                    ORDER BY prh.create_date DESC
                    """,
            nativeQuery = true
    )
    Page<PrHeaderProjection> searchBy(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("fromRequestDate") Instant fromRequestDate,
            @Param("toRequestDate") Instant toRequestDate,
            @Param("remainingStock") boolean remainingStock,
            @Param("purGroupId") Long purGroupId,
            @Param("purOrgId") Long purOrgId,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT
                        prh.id                    AS id,
                        prh.code                  AS code,
                        prh.name                  AS name,
                        prh.type                  AS type,
                        prh.trans_code            AS transCode,
                        prh.trans_type            AS transType,
                        prh.purchase_type         AS purchaseType,
                        prh.currency              AS currency,
                        prh.exchange_rate         AS exchangeRate,
                        prh.exchange_type         AS exchangeType,
                        prh.refer_type            AS referType,
                        prh.refer_no              AS referNo,
                        prh.contract_no           AS contractNo,
                        prh.exchange_effect_date  AS exchangeEffectDate,
                        prh.total_amount          AS totalAmount,
                        prh.base_amount           AS baseAmount,
                        prh.request_date          AS requestDate,
                        prh.requester             AS requester,
                        prh.org_id                AS orgId,
                        prh.emp_id                AS empId,
                        prh.promise_date          AS promiseDate,
                        prh.due_date              AS dueDate,
                        prh.close_date            AS closeDate,
                        prh.payment_term          AS paymentTerm,
                        prh.payment_term_day      AS paymentTermDay,
                        prh.request_status        AS requestStatus,
                        prh.description           AS description,
                        prh.responsible_id        AS responsibleId,
                        prh.company_id            AS companyId,
                        prh.create_date           AS createDate,
                        prh.create_by             AS createBy,
                        prh.modified_date         AS modifiedDate,
                        prh.update_by             AS updateBy,
                        prh.version               AS version,
                        prh.status                AS status
                    FROM {h-schema}pr_header prh
                    WHERE prh.company_id = :cid
                      AND (
                            LOWER(COALESCE(prh.code, '') || COALESCE(prh.name, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND ('#' IN :types OR prh.type IN :types)
                      AND (:code = '#' OR prh.code LIKE %:code%)
                      AND (:name = '#' OR prh.name LIKE %:name%)
                      AND (prh.request_date >= COALESCE(:fromRequestDate, prh.request_date))
                      AND (prh.request_date <= COALESCE(:toRequestDate, prh.request_date))
                      AND ('#' = :requestStatus OR prh.request_status = :requestStatus)
                      AND ('#' IN (:creators) OR prh.create_by IN (:creators))
                      AND (-1 IN (:statuses) OR prh.status IN (:statuses))
                      AND (
                        :statusWork = -1
                        OR (:statusWork = 0 AND prh.create_by = :uid)
                        OR (
                           :statusWork IN (1, 2)
                            AND (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = prh.id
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
                                    WHERE wt.root_id = prh.id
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
                    ORDER BY prh.create_date DESC
                    """,
            nativeQuery = true
    )
    Page<PrHeaderProjection> searchWithTask(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("code") String code,
            @Param("name") String name,
            @Param("fromRequestDate") Instant fromRequestDate,
            @Param("toRequestDate") Instant toRequestDate,
            @Param("requestStatus") String requestStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("statusWork") Integer statusWork,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT
                        prh.id                    AS id,
                        prh.code                  AS code,
                        prh.name                  AS name,
                        prh.type                  AS type,
                        prh.trans_code            AS transCode,
                        prh.trans_type            AS transType,
                        prh.purchase_type         AS purchaseType,
                        prh.currency              AS currency,
                        prh.exchange_rate         AS exchangeRate,
                        prh.exchange_type         AS exchangeType,
                        prh.refer_type            AS referType,
                        prh.refer_no              AS referNo,
                        prh.contract_no           AS contractNo,
                        prh.exchange_effect_date  AS exchangeEffectDate,
                        prh.total_amount          AS totalAmount,
                        prh.base_amount           AS baseAmount,
                        prh.request_date          AS requestDate,
                        prh.requester             AS requester,
                        prh.org_id                AS orgId,
                        prh.emp_id                AS empId,
                        prh.promise_date          AS promiseDate,
                        prh.due_date              AS dueDate,
                        prh.close_date            AS closeDate,
                        prh.payment_term          AS paymentTerm,
                        prh.payment_term_day      AS paymentTermDay,
                        prh.request_status        AS requestStatus,
                        prh.description           AS description,
                        prh.responsible_id        AS responsibleId,
                        prh.company_id            AS companyId,
                        prh.create_date           AS createDate,
                        prh.create_by             AS createBy,
                        prh.modified_date         AS modifiedDate,
                        prh.update_by             AS updateBy,
                        prh.version               AS version,
                        prh.status                AS status
                    FROM {h-schema}pr_header prh
                    WHERE prh.company_id = :cid
                      AND (
                            LOWER(COALESCE(prh.code, '') || COALESCE(prh.name, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND ('#' IN :types OR prh.type IN :types)
                      AND (:code = '#' OR prh.code LIKE %:code%)
                      AND (:name = '#' OR prh.name LIKE %:name%)
                      AND (prh.request_date >= COALESCE(:fromRequestDate, prh.request_date))
                      AND (prh.request_date <= COALESCE(:toRequestDate, prh.request_date))
                      AND ('#' = :requestStatus OR prh.request_status = :requestStatus)
                      AND ('#' IN (:creators) OR prh.create_by IN (:creators))
                      AND (-1 IN (:statuses) OR prh.status IN (:statuses))
                      AND (
                            prh.create_by = :uid

                            OR EXISTS (
                                SELECT 1
                                FROM {h-schema}workflow_task wt
                                INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                WHERE wt.root_id = prh.id
                                    AND wi.involve_type = 'user'
                                    AND wi.role = 'responsible'
                                    AND wi.involve_id = :uid
                            )

                            OR EXISTS (
                                SELECT 1
                                FROM {h-schema}workflow_task wt
                                INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                WHERE wt.root_id = prh.id
                                    AND wi.involve_type = 'group'
                                    AND wi.role = 'responsible'
                                    AND array_position(wg.involve_ids, :uid) IS NOT NULL
                            )

                            OR EXISTS (
                                 SELECT 1
                                 FROM {h-schema}involve i
                                 JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                 JOIN {h-schema}pur_org po ON po.id = ANY (pg.orgs)
                                 WHERE i.company_id = :cid
                                    AND pg.status = 1
                                    AND i.entity = 'PurGroup'
                                    AND i.involve_id = :uid
                                    AND (
                                        i.role = 'admin'
                                        OR (
                                            i.role = 'member'
                                            AND (
                                                (pg.permission = 'READ_ONLY' AND prh.create_by = :uid)
                                                OR (pg.permission = 'READ_GROUP')
                                            )
                                        )
                                    )
                                    AND prh.org_id = ANY (po.orgs)
                            )
                      )
                    ORDER BY prh.create_date DESC
                    """,
            nativeQuery = true
    )
    Page<PrHeaderProjection> searchAll(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("code") String code,
            @Param("name") String name,
            @Param("fromRequestDate") Instant fromRequestDate,
            @Param("toRequestDate") Instant toRequestDate,
            @Param("requestStatus") String requestStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            Pageable pageable
    );

    @Query(value = """
            SELECT DISTINCT prh.*
            FROM {h-schema}pr_header prh
            JOIN {h-schema}pr_transaction prt
                   ON prt.header_id = prh.id
            LEFT JOIN (
                SELECT ru.source_trans_id AS sid, SUM(ru.quantity) AS total_qty
                FROM {h-schema}ref_usage ru
                WHERE ru.source_type = 'PR'
                GROUP BY ru.source_trans_id
            ) prUsageSum ON prUsageSum.sid = prt.id
            JOIN {h-schema}pur_org po ON po.id = :purOrgId
            WHERE prh.company_id = :cid
              AND prh.status = 1
              AND (
                    LOWER(CONCAT(COALESCE(prh.code, ''), COALESCE(prh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (:remainingStock = false 
                   OR (prt.quantity - COALESCE(prUsageSum.total_qty, 0) > 0))
              AND (:siteId = -1 OR prt.site_id = :siteId)
              AND (prh.create_by = :uid 
                OR EXISTS (
                    SELECT 1
                    FROM unnest(po.orgs) o
                    WHERE o = prh.org_id
                ))
            """,
            nativeQuery = true)
    Page<PrHeader> searchForRef(
            @Param("cid") Long cid,
            @Param("purOrgId") Long purOrgId,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("remainingStock") boolean remainingStock,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT
                        prh.id                    AS id,
                        prh.code                  AS code,
                        prh.name                  AS name,
                        prh.type                  AS type,
                        prh.trans_code            AS transCode,
                        prh.trans_type            AS transType,
                        prh.purchase_type         AS purchaseType,
                        prh.currency              AS currency,
                        prh.exchange_rate         AS exchangeRate,
                        prh.exchange_type         AS exchangeType,
                        prh.refer_type            AS referType,
                        prh.refer_no              AS referNo,
                        prh.contract_no           AS contractNo,
                        prh.exchange_effect_date  AS exchangeEffectDate,
                        prh.total_amount          AS totalAmount,
                        prh.base_amount           AS baseAmount,
                        prh.request_date          AS requestDate,
                        prh.requester             AS requester,
                        prh.org_id                AS orgId,
                        prh.emp_id                AS empId,
                        prh.promise_date          AS promiseDate,
                        prh.due_date              AS dueDate,
                        prh.close_date            AS closeDate,
                        prh.payment_term          AS paymentTerm,
                        prh.payment_term_day      AS paymentTermDay,
                        prh.request_status        AS requestStatus,
                        prh.description           AS description,
                        prh.responsible_id        AS responsibleId,
                        prh.company_id            AS companyId,
                        prh.create_date           AS createDate,
                        prh.create_by             AS createBy,
                        prh.modified_date         AS modifiedDate,
                        prh.update_by             AS updateBy,
                        prh.version               AS version,
                        prh.status                AS status
                    FROM {h-schema}pr_header prh
                    WHERE prh.company_id = :cid
                      AND (
                            LOWER(COALESCE(prh.code, '') || COALESCE(prh.name, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND ('#' IN (:types) OR prh.type IN (:types))
                      AND (:code = '#' OR prh.code LIKE %:code%)
                      AND (:name = '#' OR prh.name LIKE %:name%)
                      AND (prh.request_date >= COALESCE(:fromRequestDate, prh.request_date))
                      AND (prh.request_date <= COALESCE(:toRequestDate, prh.request_date))
                      AND ('#' = :requestStatus OR prh.request_status = :requestStatus)
                      AND ('#' IN (:creators) OR prh.create_by IN (:creators))
                      AND (-1 IN (:statuses) OR prh.status IN (:statuses))
                      AND (
                        :statusWork = -1
                        OR (:statusWork = 0 AND prh.create_by = :uid)
                        OR (
                           :statusWork IN (1, 2)
                            AND (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = prh.id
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
                                    WHERE wt.root_id = prh.id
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
                    ORDER BY prh.create_date DESC
                    """,
            nativeQuery = true
    )
    Stream<PrHeaderProjection> listWithTask(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("code") String code,
            @Param("name") String name,
            @Param("fromRequestDate") Instant fromRequestDate,
            @Param("toRequestDate") Instant toRequestDate,
            @Param("requestStatus") String requestStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("statusWork") Integer statusWork
    );


    @Query(
            value = """
                    SELECT
                        prh.id                    AS id,
                        prh.code                  AS code,
                        prh.name                  AS name,
                        prh.type                  AS type,
                        prh.trans_code            AS transCode,
                        prh.trans_type            AS transType,
                        prh.purchase_type         AS purchaseType,
                        prh.currency              AS currency,
                        prh.exchange_rate         AS exchangeRate,
                        prh.exchange_type         AS exchangeType,
                        prh.refer_type            AS referType,
                        prh.refer_no              AS referNo,
                        prh.contract_no           AS contractNo,
                        prh.exchange_effect_date  AS exchangeEffectDate,
                        prh.total_amount          AS totalAmount,
                        prh.base_amount           AS baseAmount,
                        prh.request_date          AS requestDate,
                        prh.requester             AS requester,
                        prh.org_id                AS orgId,
                        prh.emp_id                AS empId,
                        prh.promise_date          AS promiseDate,
                        prh.due_date              AS dueDate,
                        prh.close_date            AS closeDate,
                        prh.payment_term          AS paymentTerm,
                        prh.payment_term_day      AS paymentTermDay,
                        prh.request_status        AS requestStatus,
                        prh.description           AS description,
                        prh.responsible_id        AS responsibleId,
                        prh.company_id            AS companyId,
                        prh.create_date           AS createDate,
                        prh.create_by             AS createBy,
                        prh.modified_date         AS modifiedDate,
                        prh.update_by             AS updateBy,
                        prh.version               AS version,
                        prh.status                AS status
                    FROM {h-schema}pr_header prh
                    WHERE prh.company_id = :cid
                      AND (
                            LOWER(COALESCE(prh.code, '') || COALESCE(prh.name, ''))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND ('#' IN (:types) OR prh.type IN (:types))
                      AND (:code = '#' OR prh.code LIKE %:code%)
                      AND (:name = '#' OR prh.name LIKE %:name%)
                      AND (prh.request_date >= COALESCE(:fromRequestDate, prh.request_date))
                      AND (prh.request_date <= COALESCE(:toRequestDate, prh.request_date))
                      AND ('#' = :requestStatus OR prh.request_status = :requestStatus)
                      AND ('#' IN (:creators) OR prh.create_by IN (:creators))
                      AND (-1 IN (:statuses) OR prh.status IN (:statuses))
                      AND (
                            prh.create_by = :uid

                            OR EXISTS (
                                SELECT 1
                                FROM {h-schema}workflow_task wt
                                INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                WHERE wt.root_id = prh.id
                                    AND wi.involve_type = 'user'
                                    AND wi.role = 'responsible'
                                    AND wi.involve_id = :uid
                            )

                            OR EXISTS (
                                SELECT 1
                                FROM {h-schema}workflow_task wt
                                INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                                WHERE wt.root_id = prh.id
                                    AND wi.involve_type = 'group'
                                    AND wi.role = 'responsible'
                                    AND array_position(wg.involve_ids, :uid) IS NOT NULL
                            )

                            OR EXISTS (
                                 SELECT 1
                                 FROM {h-schema}involve i
                                 JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                                 JOIN {h-schema}pur_org po ON po.id = ANY (pg.orgs)
                                 WHERE i.company_id = :cid
                                    AND pg.status = 1
                                    AND i.entity = 'PurGroup'
                                    AND i.involve_id = :uid
                                    AND (
                                        i.role = 'admin'
                                        OR (
                                            i.role = 'member'
                                            AND (
                                                (pg.permission = 'READ_ONLY' AND prh.create_by = :uid)
                                                OR (pg.permission = 'READ_GROUP')
                                            )
                                        )
                                    )
                                    AND prh.org_id = ANY (po.orgs)
                            )
                      )
                    ORDER BY prh.create_date DESC
                    """,
            nativeQuery = true
    )
    Stream<PrHeaderProjection> listAll(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("code") String code,
            @Param("name") String name,
            @Param("fromRequestDate") Instant fromRequestDate,
            @Param("toRequestDate") Instant toRequestDate,
            @Param("requestStatus") String requestStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses
    );

    @Query(value = """
                SELECT
                    COUNT(prh.id) AS countAll,
            
                    SUM(
                        CASE
                            WHEN (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = prh.id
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
                                    WHERE wt.root_id = prh.id
                                        AND wi.involve_type = 'group'
                                        AND wi.role = 'responsible'
                                        AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                        AND wt.status IN (0, 1)
                                )
                            )
                            THEN 1 ELSE 0
                        END
                    ) AS countPending,
            
                    SUM(
                        CASE
                            WHEN (
                                EXISTS (
                                    SELECT 1
                                    FROM {h-schema}workflow_task wt
                                    INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                                    WHERE wt.root_id = prh.id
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
                                    WHERE wt.root_id = prh.id
                                        AND wi.involve_type = 'group'
                                        AND wi.role = 'responsible'
                                        AND array_position(wg.involve_ids, :uid) IS NOT NULL
                                        AND wt.status IN (2, 3)
                                )
                            )
                            THEN 1 ELSE 0
                        END
                    ) AS countApproved,
            
                    SUM(
                        CASE WHEN prh.create_by = :uid THEN 1 ELSE 0 END
                    ) AS countRequest
            
                FROM {h-schema}pr_header prh
                WHERE prh.company_id = :cid
                    AND (
                        prh.create_by = :uid
                        OR EXISTS (
                            SELECT 1
                            FROM {h-schema}workflow_task wt
                            INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                            WHERE wt.root_id = prh.id
                                AND wi.involve_type = 'user'
                                AND wi.role = 'responsible'
                                AND wi.involve_id = :uid
                        )
                        OR EXISTS (
                            SELECT 1
                            FROM {h-schema}workflow_task wt
                            INNER JOIN {h-schema}workflow_task_involve wi ON wt.id = wi.task_id
                            INNER JOIN {h-schema}workflow_group wg ON wi.involve_id = wg.code AND wg.company_id = :cid
                            WHERE wt.root_id = prh.id
                                AND wi.involve_type = 'group'
                                AND wi.role = 'responsible'
                                AND array_position(wg.involve_ids, :uid) IS NOT NULL
                        )
                        OR EXISTS (
                             SELECT 1
                             FROM {h-schema}involve i
                             JOIN {h-schema}pur_group pg ON pg.id = i.entity_id
                             JOIN {h-schema}pur_org po ON po.id = ANY (pg.orgs)
                             WHERE i.company_id = :cid
                                AND pg.status = 1
                                AND i.entity = 'PurGroup'
                                AND i.involve_id = :uid
                                AND (
                                    i.role = 'admin'
                                    OR (
                                        i.role = 'member'
                                        AND (
                                            (pg.permission = 'READ_ONLY' AND prh.create_by = :uid)
                                            OR (pg.permission = 'READ_GROUP')
                                        )
                                    )
                                )
                                AND prh.org_id = ANY (po.orgs)
                        )
                  )
            """, nativeQuery = true)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    @Transactional
    @Modifying
    @Query("""
            UPDATE PrHeader prh
            SET
                prh.requestStatus = 'close',
                prh.dueDate = :dueDate
            WHERE prh.companyId = :cid
                AND prh.code IN :closeHeaderCodes
            """)
    int updateRequestStatusClose(
            @Param("cid") Long cid,
            @Param("closeHeaderCodes") Set<String> closeHeaderCodes,
            @Param("dueDate") Instant dueDate
    );

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
                UPDATE PrHeader prh
                SET prh.requestStatus = 'partial'
                WHERE prh.companyId = :cid
                  AND (prh.requestStatus IS NULL OR prh.requestStatus = 'open')
                  AND prh.code IN (
                      SELECT ru.sourceCode
                      FROM RefUsage ru
                      WHERE ru.companyId = :cid
                        AND ru.targetCode = :poHeaderCode
                        AND ru.targetType = 'PO'
                        AND ru.sourceType = 'PR'
                  )
            """)
    int updateRequestStatusPartialByRefUsage(
            @Param("cid") Long cid,
            @Param("poHeaderCode") String poHeaderCode
    );

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
                UPDATE PrHeader prh
                SET prh.requestStatus = 'open'
                WHERE prh.companyId = :cid
                  AND prh.requestStatus <> 'open'
                  AND prh.code IN (
                      SELECT ru.sourceCode
                      FROM RefUsage ru
                      WHERE ru.companyId = :cid
                        AND ru.targetCode = :poHeaderCode
                        AND ru.targetType = 'PO'
                        AND ru.sourceType = 'PR'
                      GROUP BY ru.sourceCode
                      HAVING SUM(COALESCE(ru.quantity, 0)) = 0
                  )
            """)
    int updateRequestStatusOpenByRefUsage(
            @Param("cid") Long cid,
            @Param("poHeaderCode") String poHeaderCode
    );

    @Transactional
    @Modifying
    @Query(
            value = """
                    WITH transaction_summary AS (
                        SELECT
                            header_id,
                            SUM(total_amount) AS sum_total_amount
                        FROM {h-schema}pr_transaction
                        WHERE company_id = :cid 
                            AND header_id IN (:headerIds)
                        GROUP BY header_id
                    )
                    UPDATE {h-schema}pr_header h
                    SET total_amount = t.sum_total_amount
                    FROM transaction_summary t
                    WHERE h.id = t.header_id
                      and h.company_id = :cid
                      AND h.id IN (:headerIds)
                    """,
            nativeQuery = true
    )
    void updateTotalAmount(@Param("cid") Long cid, @Param("headerIds") Set<Long> headerIds);

    @Query("""
            SELECT ph
            FROM PrHeader ph
            WHERE ph.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(ph.code, ''), COALESCE(ph.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ph.requestDate >= COALESCE(:fromDate, ph.requestDate)
              AND ph.requestDate <= COALESCE(:toDate, ph.requestDate)
              AND ('#' IN :types OR ph.type IN :types)
              AND (-1 IN :orgIds OR ph.orgId IN :orgIds)
              AND (-1 IN :empIds OR ph.empId IN :empIds)
              AND ('#' IN :creators OR ph.createBy IN :creators)
              AND (-1 IN :statuses OR ph.status IN :statuses)
            ORDER BY ph.requestDate DESC
            """)
    List<PrHeader> searchForPurchaseRequisitionReport(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("types") Set<String> types,
            @Param("orgIds") Set<Long> orgIds,
            @Param("empIds") Set<Long> empIds,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses
    );

    @Query("""
            SELECT ph
            FROM PrHeader ph
            WHERE ph.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(ph.code, ''), COALESCE(ph.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ph.requestDate >= COALESCE(:fromDate, ph.requestDate)
              AND ph.requestDate <= COALESCE(:toDate, ph.requestDate)
              AND ('#' IN :types OR ph.type IN :types)
              AND (-1 IN :orgIds OR ph.orgId IN :orgIds)
              AND (-1 IN :empIds OR ph.empId IN :empIds)
              AND ('#' IN :creators OR ph.createBy IN :creators)
              AND (-1 IN :statuses OR ph.status IN :statuses)
              AND EXISTS (
                    SELECT 1
                    FROM PrTransaction pt
                    WHERE pt.headerCode = ph.code
                      AND pt.companyId = ph.companyId
                      AND (-1 IN :itemIds OR pt.itemId IN :itemIds)
                      AND (-1 IN :warehouseIds OR pt.warehouseId IN :warehouseIds)
                  )
            ORDER BY ph.requestDate ASC
            """)
    Page<PrHeader> searchForPurchaseRequisitionReportPage(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("types") Set<String> types,
            @Param("orgIds") Set<Long> orgIds,
            @Param("empIds") Set<Long> empIds,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("itemIds") Set<Long> itemIds,
            @Param("warehouseIds") Set<Long> warehouseIds,
            Pageable pageable
    );

    @Transactional
    @Modifying
    @Query(value = """
            WITH transaction_summary AS (
                SELECT
                    header_id,
                    SUM(total_amount) AS sum_total_amount
                FROM {h-schema}pr_transaction
                WHERE company_id=:companyId and header_id = :headerId
                GROUP BY header_id
            )
            UPDATE {h-schema}pr_header h
            SET total_amount = t.sum_total_amount
            FROM transaction_summary t
            WHERE h.id = t.header_id
              and h.company_id= :companyId
              AND h.id = :headerId
            """, nativeQuery = true)
    void updateTotalAmount(@Param("companyId") Long companyId, @Param("headerId") Long headerId);

    @Query("""
            SELECT DISTINCT ph.companyId
            FROM PrHeader ph
            WHERE ph.dueDate IS NOT NULL
              AND ph.dueDate < :expiredBefore
              AND (ph.requestStatus IS NULL OR ph.requestStatus <> 'close')
            """)
    Set<Long> findCompanyIdsHasExpiredPrs(@Param("expiredBefore") Instant expiredBefore);

    @Query("""
            SELECT ph
            FROM PrHeader ph
            WHERE ph.companyId = :companyId
              AND ph.dueDate IS NOT NULL
              AND ph.dueDate < :expiredBefore
              AND (ph.requestStatus IS NULL OR ph.requestStatus <> 'close')
            """)
    List<PrHeader> findExpiredPrs(
            @Param("companyId") Long companyId,
            @Param("expiredBefore") Instant expiredBefore
    );

}
