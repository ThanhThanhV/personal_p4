package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.model.GrTransaction;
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
public interface GrTransactionRepo extends BaseRepo<GrTransaction, Long> {

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.headerId = :headerId)
              AND (:itemId = -1L OR grt.itemId = :itemId)
              AND (:siteId = -1L OR grt.siteId = :siteId)
              AND (:warehouseId = -1L OR grt.warehouseId = :warehouseId)
              AND (:status = -1 OR grt.status = :status)
            """)
    Page<GrTransactionDTO> search(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("itemId") Long itemId,
            @Param("siteId") Long siteId,
            @Param("warehouseId") Long warehouseId,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode, pot.refHeaderCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, pot.unit, pot.taxType, pot.orgId, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            INNER JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            WHERE grt.companyId = :cid
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND ('#' IN :grHeaderCodes OR grh.code IN :grHeaderCodes)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
              AND (grh.documentDate >= COALESCE(:fromDocumentDate, grh.documentDate))
              AND (grh.documentDate <= COALESCE(:toDocumentDate, grh.documentDate))
              AND (-1 = :status OR grh.status = :status)
            """)
    Stream<GrTransactionDTO> getListBy(
            @Param("cid") Long cid,
            @Param("supplier") String supplier,
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            @Param("fromDocumentDate") Date fromDocumentDate,
            @Param("toDocumentDate") Date toDocumentDate,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode, pot.refHeaderCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, pot.unit, pot.taxType, pot.orgId, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            INNER JOIN GrHeader grh ON grh.id = grt.headerId
            INNER JOIN GrTransaction refGrt ON refGrt.headerId = (
                SELECT refGrh.id
                FROM GrHeader refGrh
                WHERE refGrh.code = grh.refCode
                  AND ('#' IN :grHeaderCodes OR refGrh.code IN :grHeaderCodes)
                  AND (refGrh.documentDate >= COALESCE(:fromDocumentDate, refGrh.documentDate))
                  AND (refGrh.documentDate <= COALESCE(:toDocumentDate, refGrh.documentDate))
                  AND (:status = -1 OR refGrh.status = :status)
            )
            LEFT JOIN PoTransaction pot ON pot.id = refGrt.refId
            INNER JOIN PoHeader poh ON poh.id = pot.headerId
            WHERE refGrt.companyId = :cid
              AND grh.refCode IS NOT NULL
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
            """)
    Stream<GrTransactionDTO> getRefGrList(
            @Param("cid") Long cid,
            @Param("supplier") String supplier,
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            @Param("fromDocumentDate") Date fromDocumentDate,
            @Param("toDocumentDate") Date toDocumentDate,
            @Param("status") Integer status
    );

    Optional<GrTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<GrTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    Stream<GrTransaction> findByCompanyIdAndHeaderId(Long cid, Long headerId);

    void deleteByCompanyIdAndIdIn(Long companyId, Set<Long> ids);

    @Query("""
            SELECT grt
            FROM GrTransaction grt
            WHERE grt.companyId = :cid
              AND (grt.headerId = :headerId)
              AND (-1 IN :ignoreIds OR grt.id NOT IN :ignoreIds)
            """)
    Stream<GrTransaction> getGrTransactionBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    /*@Query("""
            SELECT grt
            FROM GrTransaction grt
            WHERE grt.companyId = :cid
              AND (grt.refCode IN :poTransactionCodes)
              AND (-1 IN :ignoreIds OR grt.id NOT IN :ignoreIds)
            """)
    Stream<GrTransaction> getGrTransactionBy(
            @Param("cid") Long cid,
            @Param("poTransactionCodes") Set<String> poTransactionCodes,
            @Param("ignoreIds") Set<Long> ignoreIds
    );*/

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                NEW com.xdp.po.dto.RemainingInfoDTO(
                    COALESCE(p.totalQuantity, 0),
                    COALESCE(d.draftQuantity, 0),
                    COALESCE(u.usedQuantity, 0)
                )
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN (
                SELECT  g.refId AS refId,
                        SUM(g.quantity) AS draftQuantity
                FROM GrTransaction g
                JOIN GrHeader gh ON gh.id = g.headerId
                WHERE g.companyId = :cid AND gh.status = 5
                GROUP BY g.refId
            ) d ON d.refId = grt.refId
            LEFT JOIN (
                SELECT  pot.id AS poTransId,
                        SUM(pot.quantity) AS totalQuantity
                FROM PoTransaction pot
                JOIN PoHeader poh ON poh.id = pot.headerId
                WHERE pot.companyId = :cid
                GROUP BY pot.id
            ) p ON p.poTransId = grt.refId
            LEFT JOIN (
                SELECT  ru.sourceTransId AS poTransId,
                        SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'PO' AND ru.targetType = 'GR'
                GROUP BY ru.sourceTransId
            ) u ON u.poTransId = grt.refId
            WHERE grt.companyId = :cid
              AND grt.headerId = :headerId
            """)
    Stream<GrTransactionDTO> getByHeaderId(@Param("cid") Long cid, @Param("headerId") Long headerId);

    @Query(
            value = """
                    WITH 
                        /* 1) Lấy toàn bộ ref_id của header hiện tại */
                        base_ref AS MATERIALIZED (
                            SELECT DISTINCT ref_id
                            FROM scm_po_service.gr_transaction
                            WHERE company_id = :cid
                              AND header_id = :headerId
                        ),

                        /* 2) Tổng draft tất cả GR status=5 CHỈ ref liên quan */
                        draft_total AS MATERIALIZED (
                            SELECT 
                                g.ref_id,
                                SUM(g.quantity) AS total_draft
                            FROM scm_po_service.gr_transaction g
                            JOIN scm_po_service.gr_header gh 
                                ON gh.id = g.header_id
                            WHERE gh.status = 5
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_ref br
                                    WHERE br.ref_id = g.ref_id
                                )
                            GROUP BY g.ref_id
                        ),

                        /* 3) Draft của chính GR hiện tại */
                        draft_this AS MATERIALIZED (
                            SELECT 
                                g.ref_id,
                                g.header_id,
                                SUM(g.quantity) AS draft_qty
                            FROM scm_po_service.gr_transaction g
                            JOIN scm_po_service.gr_header gh 
                                ON gh.id = g.header_id
                            WHERE gh.status = 5
                              AND g.header_id = :headerId
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_ref br
                                    WHERE br.ref_id = g.ref_id
                                )
                            GROUP BY g.ref_id, g.header_id
                        ),

                        /* 4) Tổng USED của PO → GR CHỈ ref liên quan */
                        used_total AS MATERIALIZED (
                            SELECT 
                                ru.source_trans_id AS ref_id,
                                SUM(ru.quantity) AS total_used
                            FROM scm_po_service.ref_usage ru
                            WHERE ru.source_type = 'PO'
                              AND ru.target_type = 'GR'
                              AND EXISTS (
                                    SELECT 1 
                                    FROM base_ref br 
                                    WHERE br.ref_id = ru.source_trans_id
                                )
                            GROUP BY ru.source_trans_id
                        ),

                        /* 5) USED thuộc đúng GR này */
                        used_this AS MATERIALIZED (
                            SELECT 
                                ru.source_trans_id AS ref_id,
                                ru.target_trans_id AS grt_id,
                                SUM(ru.quantity) AS used_qty
                            FROM scm_po_service.ref_usage ru
                            WHERE ru.source_type = 'PO'
                              AND ru.target_type = 'GR'
                              AND EXISTS (
                                    SELECT 1 
                                    FROM base_ref br 
                                    WHERE br.ref_id = ru.source_trans_id
                                )
                            GROUP BY ru.source_trans_id, ru.target_trans_id
                        ),

                        /* 6) Tổng PO Quantity CHỈ ref liên quan */
                        po_total AS MATERIALIZED (
                            SELECT 
                                pot.id AS ref_id,
                                SUM(pot.quantity) AS total_quantity
                            FROM scm_po_service.po_transaction pot
                            WHERE EXISTS (
                                    SELECT 1
                                    FROM base_ref br
                                    WHERE br.ref_id = pot.id
                                )
                            GROUP BY pot.id
                        )

                    SELECT 
                        /* ---- GR Transaction ---- */
                        grt.id AS id,
                        grt.code AS code,
                        grt.header_id AS headerId,
                        grt.header_code AS headerCode,

                        grt.ref_id AS refId,
                        grt.ref_code AS refCode,
                        grt.ref_header_code AS refHeaderCode,

                        grt.item_id AS itemId,
                        grt.item_code AS itemCode,
                        grt.item_name AS itemName,

                        grt.site_id AS siteId,
                        grt.warehouse_id AS warehouseId,
                        grt.org_id AS orgId,

                        grt.unit AS unit,
                        grt.location AS location,

                        grt.quantity AS quantity,
                        grt.unit_cost AS unitCost,
                        grt.total_amount AS totalAmount,

                        grt.description AS description,

                        grt.company_id AS companyId,
                        grt.create_date AS createDate,
                        grt.create_by AS createBy,
                        grt.modified_date AS modifiedDate,
                        grt.update_by AS updateBy,
                        grt.version AS version,
                        grt.status AS status,

                        /* ---- Remaining Info ---- */

                        /* Tổng quantity của PO */
                        COALESCE(po.total_quantity, 0) AS totalQuantity,

                        /* Draft tổng của các GR khác */
                        COALESCE(dt.total_draft, 0) AS draftQuantity,

                        /* Used tổng */
                        COALESCE(ut.total_used, 0) AS usedQuantity,

                        /* Draft other */
                        GREATEST(
                            COALESCE(dt.total_draft, 0) 
                            - COALESCE(dh.draft_qty, 0),
                            0
                        ) AS otherDraftQuantity,

                        /* Used other */
                        GREATEST(
                            COALESCE(ut.total_used, 0) 
                            - COALESCE(uh.used_qty, 0),
                            0
                        ) AS otherUsedQuantity

                    FROM scm_po_service.gr_transaction grt
                    LEFT JOIN po_total po 
                        ON po.ref_id = grt.ref_id
                    LEFT JOIN draft_total dt 
                        ON dt.ref_id = grt.ref_id
                    LEFT JOIN draft_this dh 
                        ON dh.ref_id = grt.ref_id 
                       AND dh.header_id = grt.header_id
                    LEFT JOIN used_total ut 
                        ON ut.ref_id = grt.ref_id
                    LEFT JOIN used_this uh 
                        ON uh.ref_id = grt.ref_id
                       AND uh.grt_id = grt.id

                    WHERE grt.company_id = :cid
                      AND grt.header_id = :headerId
                    """,
            nativeQuery = true
    )
    Stream<GrTransactionProjection> findByHeaderId(
            @Param("cid") Long companyId,
            @Param("headerId") Long headerId
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            WHERE grt.companyId = :cid
              AND (grt.headerId IN :headerIds)
            """)
    Stream<GrTransactionDTO> findByHeaderIds(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.code = :code)
              AND (grt.status IN (1, 2, 5))
            """)
    Optional<GrTransactionDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.code IN :codes)
              AND (grt.status IN (1, 2, 5))
            """)
    Stream<GrTransactionDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.id IN :ids)
            """)
    Stream<GrTransactionDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.headerCode = :headerCode)
              AND (-1 = :status OR grt.status = :status)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerCode") String headerCode,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grt.headerId = :headerId)
              AND (-1 IN :ignoreIds OR grt.id NOT IN :ignoreIds)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    @Query("""
            SELECT DISTINCT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode, pot.refHeaderCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity, grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1 = :headerId OR grt.headerId = :headerId)
              AND (-1 IN :ids OR grt.id IN :ids)
              AND (-1 IN :headerIds OR grt.headerId IN :headerIds)
              AND (-1 = :status OR grt.status = :status)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId,
            @Param("ids") Set<Long> ids,
            @Param("headerIds") Set<Long> headerIds,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (grh.code = :refCode)
              AND (grt.status = 1)
            """)
    Stream<GrTransactionDTO> getGrTransactionDTOsBy(
            @Param("cid") Long cid,
            @Param("refCode") String refCode
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1 = :siteId OR grt.siteId = :siteId)
              AND (grt.headerId IN :headerIds)
              AND (grt.status = 1)
            """)
    Stream<GrTransactionDTO> getListDataByHeaderIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("headerIds") Set<Long> headerIds
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemCode, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1 = :siteId OR grt.siteId = :siteId)
              AND (-1 IN :transactionIds OR grt.id IN :transactionIds)
              AND (grt.status = 1)
            """)
    Stream<GrTransactionDTO> getListDataByTransactionIds(
            @Param("cid") Long cid,
            @Param("siteId") Long siteId,
            @Param("transactionIds") Set<Long> transactionIds
    );

    @Query("""
            SELECT COUNT(*)
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            WHERE grh.companyId = :cid
                AND (grt.code = :refCode)
                AND (grh.status = 1)
            """)
    long checkExitsByRefCode(Long cid, String refCode);

}
