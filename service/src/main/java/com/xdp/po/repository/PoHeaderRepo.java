package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.ViewHeaderItemDTO;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.model.PoHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PoHeaderRepo extends BaseRepo<PoHeader, Long> {

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
              )
              AND ('#' IN :types OR poh.type IN :types)
              AND ('#' IN :transCodes OR poh.transCode IN :transCodes)
              AND ('#' IN :suppliers OR poh.supplier IN :suppliers)
              AND (:code = '#' OR poh.code LIKE %:code%)
              AND (:name = '#' OR poh.name LIKE %:name%)
              AND ('#' = :orderStatus OR poh.orderStatus = :orderStatus)
              AND ('#' IN :creators OR poh.createBy IN :creators)
              AND (-1 IN (:statuses) OR poh.status IN :statuses)
              AND ('#' IN :poCodes OR poh.code IN :poCodes)
              AND (
                :statusWork = -1
                OR (:statusWork = 0 AND poh.createBy = :uid)
                OR (
                   :statusWork IN (1, 2)
                    AND (
                        EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            WHERE wt.rootId = poh.id
                                AND wi.involveType = 'user'
                                AND wi.role = 'responsible'
                                AND wi.involveId = :uid
                                AND (
                                   (:statusWork = 1 AND wt.status IN (0, 1))
                                   OR (:statusWork = 2 AND wt.status IN (2, 3))
                               )
                        )
                        OR EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                            WHERE wt.rootId = poh.id
                                AND wi.involveType = 'group'
                                AND wi.role = 'responsible'
                                AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                AND (
                                   (:statusWork = 1 AND wt.status IN (0, 1))
                                   OR (:statusWork = 2 AND wt.status IN (2, 3))
                               )
                        )
                    )
                 )
              )
            ORDER BY poh.createDate DESC
            """)
    Page<PoHeaderDTO> searchWithTask(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("transCodes") Set<String> transCodes,
            @Param("suppliers") Set<String> suppliers,
            @Param("code") String code,
            @Param("name") String name,
            @Param("orderStatus") String orderStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("statusWork") Integer statusWork,
            @Param("poCodes") Set<String> poCodes,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' IN :types OR poh.type IN :types)
              AND ('#' IN :transCodes OR poh.transCode IN :transCodes)
              AND ('#' IN :suppliers OR poh.supplier IN :suppliers)
              AND (:code = '#' OR poh.code LIKE %:code%)
              AND (:name = '#' OR poh.name LIKE %:name%)
              AND ('#' = :orderStatus OR poh.orderStatus = :orderStatus)
              AND ('#' IN :creators OR poh.createBy IN :creators)
              AND (-1 IN (:statuses) OR poh.status IN :statuses)
              AND ('#' IN :poCodes OR poh.code IN :poCodes)
              AND (
                (EXISTS (
                    SELECT 1
                    FROM Involve i
                    JOIN PurGroup pg ON pg.id = i.entityId
                    WHERE i.companyId = :cid
                        AND i.entity = 'PurGroup'
                        AND i.involveId = :uid
                        AND i.entityId = poh.purGroupId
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
                )
                OR (poh.requester = :uid)
                OR (poh.createBy = :uid)
                OR (
                    EXISTS (
                        SELECT 1
                        FROM WorkflowTask wt
                        INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                        WHERE wt.rootId = poh.id
                            AND wi.involveType = 'user'
                            AND wi.role = 'responsible'
                            AND wi.involveId = :uid
                    )
                    OR EXISTS (
                        SELECT 1
                        FROM WorkflowTask wt
                        INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                        INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                        WHERE wt.rootId = poh.id
                            AND wi.involveType = 'group'
                            AND wi.role = 'responsible'
                            AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                    )
                )
              )
            ORDER BY poh.createDate DESC
            """)
    Page<PoHeaderDTO> searchAll(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("transCodes") Set<String> transCodes,
            @Param("suppliers") Set<String> suppliers,
            @Param("code") String code,
            @Param("name") String name,
            @Param("orderStatus") String orderStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("poCodes") Set<String> poCodes,
            Pageable pageable
    );

    @Query(value = """
            SELECT DISTINCT poh
            FROM PoHeader poh
            INNER JOIN PoTransaction pot ON pot.headerId = poh.id
            LEFT JOIN (
                SELECT grt.refId AS pid,
                       SUM(grt.quantity) AS draftQuantity
                FROM GrTransaction grt
                JOIN GrHeader grh ON grh.id = grt.headerId
                WHERE grt.companyId = :cid AND grh.status = 5
                GROUP BY grt.refId
            ) g ON g.pid = pot.id
            LEFT JOIN (
                SELECT ru.sourceTransId AS pid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO' AND ru.targetType = 'GR'
                GROUP BY ru.sourceTransId
            ) r ON r.pid = pot.id
            WHERE poh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (
                    :remainingStock = FALSE
                    OR
                    (
                        CASE poh.toleranceType
                            WHEN 'unlimited' THEN TRUE
                            WHEN 'limited' THEN
                                (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                            WHEN 'missing_delivery' THEN
                                (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                            WHEN 'over_delivery' THEN
                                (
                                    ROUND(COALESCE(r.usedQuantity, 0) + COALESCE(g.draftQuantity, 0), 6)
                                    <
                                    ROUND(pot.quantity * (1 + COALESCE(poh.toleranceRate, 0) / 100), 6)
                                )
                            ELSE
                                (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                        END
                    )
                  )
              AND (:siteId = -1 OR pot.siteId = :siteId)
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND ('#' = :orderStatus OR poh.orderStatus = :orderStatus OR poh.orderStatus IS NULL)
              AND (-1 IN (:ignoreTransIds) OR pot.id NOT IN (:ignoreTransIds))
              AND (poh.status = 1)
              AND (EXISTS (
                    SELECT 1
                    FROM Involve i
                    WHERE i.companyId = :cid
                        AND i.entity = 'PurGroup'
                        AND i.entityId = poh.purGroupId
                        AND i.involveId = :uid
                  ))

            ORDER BY poh.createDate DESC
            """,
            countQuery = """
                    SELECT COUNT(DISTINCT poh.id)
                    FROM PoHeader poh
                    INNER JOIN PoTransaction pot ON pot.headerId = poh.id
                    LEFT JOIN (
                        SELECT grt.refId AS pid,
                               SUM(grt.quantity) AS draftQuantity
                        FROM GrTransaction grt
                        JOIN GrHeader grh ON grh.id = grt.headerId
                        WHERE grt.companyId = :cid AND grh.status = 5
                        GROUP BY grt.refId
                    ) g ON g.pid = pot.id
                    LEFT JOIN (
                        SELECT ru.sourceTransId AS pid,
                               SUM(ru.quantity) AS usedQuantity
                        FROM RefUsage ru
                        WHERE ru.sourceType = 'PO' AND ru.targetType = 'GR'
                        GROUP BY ru.sourceTransId
                    ) r ON r.pid = pot.id
                    WHERE poh.companyId = :cid
                      AND (
                            LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                            LIKE CONCAT('%', LOWER(:keyword), '%')
                            OR :keyword = '#'
                          )
                      AND (
                            :remainingStock = FALSE
                            OR
                            (
                                CASE poh.toleranceType
                                    WHEN 'unlimited' THEN TRUE
                                    WHEN 'limited' THEN
                                        (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                                    WHEN 'missing_delivery' THEN
                                        (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                                    WHEN 'over_delivery' THEN
                                        (
                                            ROUND(COALESCE(r.usedQuantity, 0) + COALESCE(g.draftQuantity, 0), 6)
                                            <
                                            ROUND(pot.quantity * (1 + COALESCE(poh.toleranceRate, 0) / 100), 6)
                                        )
                                    ELSE
                                        (pot.quantity - COALESCE(g.draftQuantity,0) - COALESCE(r.usedQuantity,0)) > 0
                                END
                            )
                          )
                      AND (:siteId = -1 OR pot.siteId = :siteId)
                      AND ('#' = :supplier OR poh.supplier = :supplier)
                      AND ('#' = :orderStatus OR poh.orderStatus = :orderStatus OR poh.orderStatus IS NULL)
                      AND (-1 IN (:ignoreTransIds) OR pot.id NOT IN (:ignoreTransIds))
                      AND (poh.status = 1)
                      AND (EXISTS (
                            SELECT 1
                            FROM Involve i
                            WHERE i.companyId = :cid
                                AND i.entity = 'PurGroup'
                                AND i.entityId = poh.purGroupId
                                AND i.involveId = :uid
                          ))
                    """)
    Page<PoHeader> searchForRef(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("supplier") String supplier,
            @Param("orderStatus") String orderStatus,
            @Param("remainingStock") boolean remainingStock,
            @Param("ignoreTransIds") Set<Long> ignoreTransIds,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.ViewHeaderItemDTO(poh.id, pot.id, pot.itemId)
            FROM PoHeader poh
            INNER JOIN PoTransaction pot ON pot.headerId = poh.id
            WHERE poh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (:siteId = -1 OR pot.siteId = :siteId)
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND ('#' = :orderStatus OR poh.orderStatus = :orderStatus OR poh.orderStatus IS NULL)
              AND (poh.status = 1)
              AND (EXISTS (
                    SELECT 1
                    FROM Involve i
                    WHERE i.companyId = :cid
                        AND i.entity = 'PurGroup'
                        AND i.entityId = poh.purGroupId
                        AND i.involveId = :uid
                    )
              )
            ORDER BY poh.createDate DESC
            """)
    Stream<ViewHeaderItemDTO> getViewHeaderItemDTOs(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("supplier") String supplier,
            @Param("orderStatus") String orderStatus
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' IN :types OR poh.type IN :types)
              AND ('#' IN :transCodes OR poh.transCode IN :transCodes)
              AND ('#' IN :suppliers OR poh.supplier IN :suppliers)
              AND (:code = '#' OR poh.code LIKE %:code%)
              AND (:name = '#' OR poh.name LIKE %:name%)
              AND ('#' = :orderStatus OR poh.orderStatus = :orderStatus)
              AND ('#' IN :creators OR poh.createBy IN :creators)
              AND (-1 IN (:statuses) OR poh.status IN :statuses)
              AND ('#' IN :poCodes OR poh.code IN :poCodes)
              AND (
                (EXISTS (
                    SELECT 1
                    FROM Involve i
                    JOIN PurGroup pg ON pg.id = i.entityId
                    WHERE i.companyId = :cid
                        AND i.entity = 'PurGroup'
                        AND i.involveId = :uid
                        AND i.entityId = poh.purGroupId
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
                )
                OR (poh.requester = :uid)
                OR (poh.createBy = :uid)
                OR (
                    EXISTS (
                        SELECT 1
                        FROM WorkflowTask wt
                        INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                        WHERE wt.rootId = poh.id
                            AND wi.involveType = 'user'
                            AND wi.role = 'responsible'
                            AND wi.involveId = :uid
                    )
                    OR EXISTS (
                        SELECT 1
                        FROM WorkflowTask wt
                        INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                        INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                        WHERE wt.rootId = poh.id
                            AND wi.involveType = 'group'
                            AND wi.role = 'responsible'
                            AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                    )
                )
              )
            ORDER BY poh.createDate DESC
            """)
    Stream<PoHeaderDTO> listAll(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("transCodes") Set<String> transCodes,
            @Param("suppliers") Set<String> suppliers,
            @Param("code") String code,
            @Param("name") String name,
            @Param("orderStatus") String orderStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("poCodes") Set<String> poCodes
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' IN :types OR poh.type IN :types)
              AND ('#' IN :transCodes OR poh.transCode IN :transCodes)
              AND ('#' IN :suppliers OR poh.supplier IN :suppliers)
              AND (:code = '#' OR poh.code LIKE %:code%)
              AND (:name = '#' OR poh.name LIKE %:name%)
              AND ('#' = :orderStatus OR poh.orderStatus = :orderStatus)
              AND ('#' IN :creators OR poh.createBy IN :creators)
              AND (-1 IN (:statuses) OR poh.status IN :statuses)
              AND ('#' IN :poCodes OR poh.code IN :poCodes)
              AND (
                :statusWork = -1
                OR (:statusWork = 0 AND poh.createBy = :uid)
                OR (
                   :statusWork IN (1, 2)
                    AND (
                        EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            WHERE wt.rootId = poh.id
                                AND wi.involveType = 'user'
                                AND wi.role = 'responsible'
                                AND wi.involveId = :uid
                                AND (
                                   (:statusWork = 1 AND wt.status IN (0, 1))
                                   OR (:statusWork = 2 AND wt.status IN (2, 3))
                               )
                        )
                        OR EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                            WHERE wt.rootId = poh.id
                                AND wi.involveType = 'group'
                                AND wi.role = 'responsible'
                                AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                AND (
                                   (:statusWork = 1 AND wt.status IN (0, 1))
                                   OR (:statusWork = 2 AND wt.status IN (2, 3))
                               )
                        )
                    )
                 )
              )
            ORDER BY poh.createDate DESC
            """)
    Stream<PoHeaderDTO> listWithTask(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("transCodes") Set<String> transCodes,
            @Param("suppliers") Set<String> suppliers,
            @Param("code") String code,
            @Param("name") String name,
            @Param("orderStatus") String orderStatus,
            @Param("creators") Set<String> creators,
            @Param("statuses") Set<Integer> statuses,
            @Param("statusWork") Integer statusWork,
            @Param("poCodes") Set<String> poCodes
    );

    @Query("""
                SELECT
                    COUNT(poh.id) AS countAll,
                    SUM(
                        CASE WHEN
                            (
                                EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    WHERE wt.rootId = poh.id
                                        AND wi.involveType = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involveId = :uid
                                        AND wt.status = 0
                                )
                                OR EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                                    WHERE wt.rootId = poh.id
                                        AND wi.involveType = 'group'
                                        AND wi.role = 'responsible'
                                        AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                        AND wt.status = 0
                                )
                            )
                        THEN 1 ELSE 0 END
                    ) AS countPending,
                    SUM(
                        CASE WHEN
                            (
                                EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    WHERE wt.rootId = poh.id
                                        AND wi.involveType = 'user'
                                        AND wi.role = 'responsible'
                                        AND wi.involveId = :uid
                                        AND wt.status IN (1, 3)
                                )
                                OR EXISTS (
                                    SELECT 1
                                    FROM WorkflowTask wt
                                    INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                                    INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                                    WHERE wt.rootId = poh.id
                                        AND wi.involveType = 'group'
                                        AND wi.role = 'responsible'
                                        AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                                        AND wt.status IN (1, 3)
                                )
                            )
                        THEN 1 ELSE 0 END
                    ) AS countApproved,
                    SUM(
                        CASE WHEN poh.createBy = :uid THEN 1 ELSE 0 END
                    ) AS countRequest
                FROM PoHeader poh
                WHERE poh.companyId = :cid
                    AND (
                        (EXISTS (
                            SELECT 1
                            FROM Involve i
                            JOIN PurGroup pg ON pg.id = i.entityId
                            WHERE i.companyId = :cid
                                AND i.entity = 'PurGroup'
                                AND i.involveId = :uid
                                AND i.entityId = poh.purGroupId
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
                        )
                        OR (poh.requester = :uid)
                        OR (poh.createBy = :uid)
                        OR EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            WHERE wt.rootId = poh.id
                                AND wi.involveType = 'user'
                                AND wi.role = 'responsible'
                                AND wi.involveId = :uid
                        )
                        OR EXISTS (
                            SELECT 1
                            FROM WorkflowTask wt
                            INNER JOIN WorkflowTaskInvolve wi ON wt.id = wi.taskId
                            INNER JOIN WorkflowGroup wg ON wi.involveId = wg.code AND wg.companyId = :cid
                            WHERE wt.rootId = poh.id
                                AND wi.involveType = 'group'
                                AND wi.role = 'responsible'
                                AND function('array_position', wg.involveIds, :uid) IS NOT NULL
                        )
                    )
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    Optional<PoHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<PoHeader> findByCompanyIdAndId(Long cid, Long id);

    Stream<PoHeader> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
                AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                )
                AND ('#' = :supplier OR poh.supplier = :supplier)
                AND (-1 = :status OR poh.status = :status)
                AND EXISTS (
                    SELECT 1
                    FROM PoTransaction pot
                    LEFT JOIN (
                        SELECT grt.refId AS pid,
                               SUM(grt.quantity) AS draftQuantity
                        FROM GrTransaction grt
                        JOIN GrHeader grh ON grh.id = grt.headerId
                        WHERE grt.companyId = :cid AND grh.status = 5
                        GROUP BY grt.refId
                    ) g ON g.pid = pot.id
                    LEFT JOIN (
                        SELECT ru.sourceTransId AS pid,
                               SUM(ru.quantity) AS usedQuantity
                        FROM RefUsage ru
                        WHERE ru.sourceType = 'PO' AND ru.targetType = 'GR'
                        GROUP BY ru.sourceTransId
                    ) r ON r.pid = pot.id
                    WHERE pot.headerId = poh.id
                      AND (
                          :remainingStock = FALSE OR
                          (pot.quantity - COALESCE(g.draftQuantity, 0) - COALESCE(r.usedQuantity, 0)) > 0
                      )
                )
            """)
    Stream<PoHeaderDTO> getList(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("supplier") String supplier,
            @Param("status") Integer status,
            @Param("remainingStock") boolean remainingStock
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND poh.id IN (:ids)
              AND (-1 = :status OR poh.status = :status)
            ORDER BY poh.createDate DESC, poh.code DESC
            """)
    Stream<PoHeaderDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND poh.id = (:id)
            """)
    Optional<PoHeaderDTO> getById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND poh.code = (:code)
            """)
    Optional<PoHeaderDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND poh.code IN (:codes)
            """)
    Stream<PoHeaderDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Transactional
    @Modifying
    @Query("""
            UPDATE PoHeader poh
            SET
                poh.orderStatus = 'close',
                poh.closeDate = :closeDate
            WHERE poh.companyId = :cid
                AND poh.code IN :closeHeaderCodes
            """)
    int updateOrderStatusClose(
            @Param("cid") Long cid,
            @Param("closeHeaderCodes") Set<String> closeHeaderCodes,
            @Param("closeDate") Instant closeDate
    );

    @Query("""
            SELECT poh
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND poh.id IN :ids
            """)
    List<PoHeader> findAllByCompanyIdAndIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Modifying
    @Transactional
    @Query(value = """
            UPDATE {h-schema}po_header ph
            SET order_status = 'open'
            WHERE ph.company_id = :cid
              AND ph.order_status IS DISTINCT FROM 'open'
              AND ph.code IN (
                  SELECT DISTINCT pt.header_code
                  FROM {h-schema}po_transaction pt
                  JOIN {h-schema}gr_transaction grt
                      ON grt.ref_id = pt.id
                     AND grt.company_id = :cid
                  JOIN {h-schema}gr_header gh
                      ON gh.id = grt.header_id
                     AND gh.company_id = :cid
                  WHERE pt.company_id = :cid
                    AND gh.code IN :grCodes
                    AND pt.header_code IS NOT NULL
              )
            """, nativeQuery = true)
    int updatePoHeaderOrderStatusOpenByGrCode(@Param("cid") Long cid,
                                              @Param("grCodes") Set<String> grCodes);

    List<PoHeader> findByCompanyId(@Param("companyId") Long companyId);

    /**
     * Đơn mua cho ô chọn nguồn của Jobfile (luồng MUA).
     *
     * <p>LUÔN loại đơn đã huỷ (4) và từ chối (3) — đó là đơn đã chết, mở hồ sơ trên chúng chỉ sinh
     * dữ liệu không ai xử lý được. Cùng quy ước với danh sách SO cho Jobfile.
     *
     * <p>{@code statuses} rỗng = không ràng buộc thêm; truyền {1} khi chặng yêu cầu "Đã duyệt".
     */
    @Query("""
            SELECT h FROM PoHeader h
            WHERE h.companyId = :cid
              AND h.status NOT IN (3, 4)
              AND (:#{#statuses == null || #statuses.isEmpty()} = TRUE OR h.status IN :statuses)
            ORDER BY h.createDate DESC
            """)
    List<PoHeader> findForJobfile(@Param("cid") Long cid, @Param("statuses") java.util.List<Integer> statuses);

    @Query("""
            SELECT poh
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND poh.orderDate >= COALESCE(:fromDate, poh.orderDate)
              AND poh.orderDate <= COALESCE(:toDate, poh.orderDate)
              AND (-1 IN :statuses OR poh.status IN :statuses)
              AND ('#' IN :types OR poh.type IN :types)
              AND ('#' IN :vendorCodes OR poh.supplier IN :vendorCodes)
              AND ('#' IN :currencyCodes OR poh.currency IN :currencyCodes)
              AND (
                    -1 IN :warehouseIds
                    OR EXISTS (
                        SELECT 1
                        FROM PoTransaction pot
                        WHERE pot.headerId = poh.id
                          AND pot.companyId = :cid
                          AND pot.warehouseId IN :warehouseIds
                    )
                  )
              AND (
                    -1 IN :itemIds
                    OR EXISTS (
                        SELECT 1
                        FROM PoTransaction pot
                        WHERE pot.headerId = poh.id
                          AND pot.companyId = :cid
                          AND pot.itemId IN :itemIds
                    )
                  )
            ORDER BY poh.orderDate DESC, poh.code ASC
            """)
    List<PoHeader> searchForPurchaseReport(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("statuses") Set<Integer> statuses,
            @Param("types") Set<String> types,
            @Param("vendorCodes") Set<String> vendorCodes,
            @Param("currencyCodes") Set<String> currencyCodes,
            @Param("warehouseIds") Set<Long> warehouseIds,
            @Param("itemIds") Set<Long> itemIds
    );

    @Query("""
            SELECT poh
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND poh.orderDate >= COALESCE(:fromDate, poh.orderDate)
              AND poh.orderDate <= COALESCE(:toDate, poh.orderDate)
              AND ('#' IN :supplierCodes OR poh.supplier IN :supplierCodes)
              AND ('#' IN :currencies OR poh.currency IN :currencies)
              AND ('#' IN :types OR poh.type IN :types)
              AND (-1 IN :statuses OR poh.status IN :statuses)
              AND (
                     -1 IN :warehouseIds
                    OR EXISTS (
                        SELECT 1
                        FROM PoTransaction pot
                        WHERE pot.headerId = poh.id
                          AND pot.companyId = :cid
                          AND pot.warehouseId IN :warehouseIds
                    )
                  )
              AND (
                     -1 IN :itemIds
                    OR EXISTS (
                        SELECT 1
                        FROM PoTransaction pot
                        WHERE pot.headerId = poh.id
                          AND pot.companyId = :cid
                          AND pot.itemId IN :itemIds
                    )
                  )
            ORDER BY poh.orderDate DESC , poh.code ASC
            """)
    List<PoHeader> searchHistoryOrder(
            @Param("cid") Long cid,
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("supplierCodes") Set<String> supplierCodes,
            @Param("currencies") Set<String> currencies,
            @Param("types") Set<String> types,
            @Param("statuses") Set<Integer> statuses,
            @Param("warehouseIds") Set<Long> warehouseIds,
            @Param("itemIds") Set<Long> itemIds
    );

    @Transactional
    @Modifying
    @Query(
            value = """
                    WITH transaction_summary AS (
                        SELECT
                            header_id,
                            SUM(COALESCE(total_amount_after_tax, 0)) AS sum_total_after_tax,
                            SUM(COALESCE(total_amount, 0)) AS sum_total_before_discount,
                            SUM(COALESCE(discount, 0)) AS sum_discount,
                            SUM(COALESCE(tax_amount, 0)) AS sum_tax_amount
                        FROM {h-schema}po_transaction
                        WHERE company_id = :cid
                            AND header_id IN (:headerIds)
                        GROUP BY header_id
                    )
                    UPDATE {h-schema}po_header h
                    SET total_amount = t.sum_total_after_tax,
                        total_discount = t.sum_discount,
                        total_amount_after_discount = (t.sum_total_before_discount - t.sum_discount),
                        total_tax_amount = t.sum_tax_amount,
                        total_amount_after_tax = ((t.sum_total_before_discount - t.sum_discount) + t.sum_tax_amount),
                        base_amount = (t.sum_total_after_tax * COALESCE(h.exchange_rate, 1))
                    FROM transaction_summary t
                    WHERE h.id = t.header_id
                      AND h.company_id = :cid
                      AND h.id IN (:headerIds)
                    """,
            nativeQuery = true
    )
    void updateTotalAmount(@Param("cid") Long cid, @Param("headerIds") Set<Long> headerIds);

    @Transactional
    @Modifying
    @Query(
            value = """
                    WITH transaction_summary AS (
                        SELECT
                            header_id,
                            SUM(COALESCE(total_amount_after_tax, 0)) AS sum_total_after_tax,
                            SUM(COALESCE(total_amount, 0)) AS sum_total_before_discount,
                            SUM(COALESCE(discount, 0)) AS sum_discount,
                            SUM(COALESCE(tax_amount, 0)) AS sum_tax_amount
                        FROM {h-schema}po_transaction
                        WHERE company_id = :companyId
                            AND header_id = :headerId
                        GROUP BY header_id
                    )
                    UPDATE {h-schema}po_header h
                    SET total_amount = t.sum_total_after_tax,
                        total_discount = t.sum_discount,
                        total_amount_after_discount = (t.sum_total_before_discount - t.sum_discount),
                        total_tax_amount = t.sum_tax_amount,
                        total_amount_after_tax = ((t.sum_total_before_discount - t.sum_discount) + t.sum_tax_amount),
                        base_amount = (t.sum_total_after_tax * COALESCE(h.exchange_rate, 1))
                    FROM transaction_summary t
                    WHERE h.id = t.header_id
                      AND h.company_id = :companyId
                      AND h.id = :headerId
                    """,
            nativeQuery = true
    )
    void updateTotalAmount(@Param("companyId") Long companyId, @Param("headerId") Long headerId);

    @Query(value = """
            SELECT DISTINCT NEW com.xdp.po.dto.PoHeaderDTO(
                poh.id, poh.code, poh.name, poh.type, poh.transCode, poh.transType,
                poh.priceListCode, poh.supplier, poh.contractNo, poh.address, poh.purOrgId, poh.purGroupId, poh.currency,
                poh.exchangeType, poh.exchangeRateEffectDate, poh.exchangeRate, poh.orderRequestDate,
                poh.orderDate, poh.deliveryDate, poh.latestGoodsReceiptDate, poh.closeDate, poh.paymentTerm,
                poh.deliveryTerms, poh.toleranceType, poh.toleranceRate, poh.totalGoodsReceiptValue,
                poh.totalAmount, poh.baseAmount, poh.requester,
                poh.orderStatus, poh.description, poh.responsibleId, poh.goodsMode,
                poh.companyId, poh.createDate, poh.createBy, poh.modifiedDate,
                poh.updateBy, poh.version, poh.status, poh.cashflowTypeId
            )
            FROM PoHeader poh
            INNER JOIN PoTransaction pot ON pot.headerId = poh.id
            LEFT JOIN (
                SELECT ru.sourceTransId AS pid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO' AND ru.targetType = 'REQ-GR'
                  AND ru.companyId = :cid AND ru.status = 1
                GROUP BY ru.sourceTransId
            ) r ON r.pid = pot.id
            WHERE poh.companyId = :cid
              AND poh.status = 1
              AND pot.status = 1
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' IN :suppliers OR poh.supplier IN :suppliers)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
            ORDER BY poh.createDate DESC
            """,
            countQuery = """
            SELECT COUNT(DISTINCT poh.id)
            FROM PoHeader poh
            INNER JOIN PoTransaction pot ON pot.headerId = poh.id
            LEFT JOIN (
                SELECT ru.sourceTransId AS pid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO' AND ru.targetType = 'REQ-GR'
                  AND ru.companyId = :cid AND ru.status = 1
                GROUP BY ru.sourceTransId
            ) r ON r.pid = pot.id
            WHERE poh.companyId = :cid
              AND poh.status = 1
              AND pot.status = 1
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' IN :suppliers OR poh.supplier IN :suppliers)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
            """)
    Page<PoHeaderDTO> findPoHeadersForReqGr(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            Pageable pageable
    );
}
