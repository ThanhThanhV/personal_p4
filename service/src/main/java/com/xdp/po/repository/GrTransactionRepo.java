package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.model.GrTransaction;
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
public interface GrTransactionRepo extends BaseRepo<GrTransaction, Long> {

    // Khoa theo ID tang dan de cac phieu gui duyet khong tranh cung so luong GR.
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM GrTransaction g WHERE g.companyId = :cid AND g.id IN :ids ORDER BY g.id")
    List<GrTransaction> lockInventorySources(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    default List<GrTransaction> inventoryLines(Long cid, Set<String> codes, Integer status) {
        return eligibleInventoryLines(cid, codes, status,
                com.xdp.po.utils.ApplicationConstants.ENTITY_INACTIVE,
                com.xdp.po.utils.ApplicationConstants.STATUS_CANCELLED,
                com.xdp.po.utils.ApplicationConstants.BusinessType.GR_PO.getValue());
    }

    @Query("""
            SELECT t FROM GrTransaction t JOIN GrHeader h ON h.id = t.headerId AND h.companyId = t.companyId
            WHERE t.companyId = :cid AND h.code IN :codes AND h.status = :status
              AND t.status NOT IN (:inactive, :cancelled) AND t.quantity > 0 AND h.transType = :grType
              AND (NULLIF(TRIM(t.headerCode), '') IS NULL OR t.headerCode = h.code)
              AND ((t.refId IS NULL AND NULLIF(TRIM(t.refHeaderCode), '') IS NULL) OR EXISTS (
                  SELECT p.id FROM PoTransaction p JOIN PoHeader ph ON ph.id = p.headerId AND ph.companyId = p.companyId
                  WHERE p.companyId = :cid AND p.id = t.refId AND ph.code = t.refHeaderCode
                    AND p.itemId = t.itemId AND p.status NOT IN (:inactive, :cancelled)
                    AND ph.status NOT IN (:inactive, :cancelled)))
            ORDER BY t.id
            """)
    List<GrTransaction> eligibleInventoryLines(
            @Param("cid") Long cid, @Param("codes") Set<String> codes, @Param("status") Integer status,
            @Param("inactive") Integer inactive, @Param("cancelled") Integer cancelled,
            @Param("grType") String grType
    );

    @Query("""
            SELECT CASE WHEN COUNT(grt) > 0 THEN true ELSE false END
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            WHERE grt.companyId = :cid
              AND grt.refId IN :refIds
              AND grt.refHeaderCode = :refHeaderCode
              AND grh.status <> 4
            """)
    boolean existsActiveReferenceToPo(
            @Param("cid") Long cid,
            @Param("refIds") Set<Long> refIds,
            @Param("refHeaderCode") String refHeaderCode
    );

    @Query("""
            SELECT g FROM GrTransaction g JOIN GrHeader h ON h.id = g.headerId
            WHERE g.companyId = :cid AND h.code = :headerCode
              AND h.status = 1 AND h.transType <> 'GI-RET'
            """)
    List<GrTransaction> findApprovedSourcesByHeaderCode(
            @Param("cid") Long cid,
            @Param("headerCode") String headerCode
    );

    @Query("""
            SELECT g FROM GrTransaction g
            JOIN GrHeader h ON h.id = g.headerId
            WHERE g.companyId = :cid
              AND g.refId IN :refIds
              AND h.transType = 'GI-RET'
              AND h.status <> 4
              AND h.id <> :currentHeaderId
            """)
    List<GrTransaction> findOtherActiveReturns(
            @Param("cid") Long cid,
            @Param("refIds") Set<Long> refIds,
            @Param("currentHeaderId") Long currentHeaderId
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode,
                grt.refId, grt.refCode, grt.refHeaderCode,
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.refId, grt.refCode, grt.refHeaderCode, COALESCE(poh.supplier, headerPo.supplier),
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, pot.unit, pot.taxType, pot.orgId, grt.location, grt.quantity, COALESCE(r.usedQuantity, 0),
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
            )
            FROM GrTransaction grt
            INNER JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            LEFT JOIN PoHeader poh ON poh.id = pot.headerId
            LEFT JOIN PoHeader headerPo ON grh.refCode IS NOT NULL AND headerPo.companyId = grh.companyId AND headerPo.code = grh.refCode
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'GR' AND ru.targetType = 'INVOICE_AP'
                GROUP BY ru.sourceTransId
            ) r ON r.sid = grt.id
            WHERE grt.companyId = :cid
              AND (poh.id IS NOT NULL OR (grt.isDiscountItem = true AND headerPo.id IS NOT NULL))
              AND ('#' IN (:suppliers) OR COALESCE(poh.supplier, headerPo.supplier) IN (:suppliers))
              AND ('#' IN :grHeaderCodes OR grh.code IN :grHeaderCodes)
              AND ('#' IN :poHeaderCodes OR COALESCE(poh.code, headerPo.code) IN :poHeaderCodes)
              AND (grh.documentDate >= COALESCE(:fromDocumentDate, grh.documentDate))
              AND (grh.documentDate <= COALESCE(:toDocumentDate, grh.documentDate))
              AND (-1 = :status OR grh.status = :status)
              AND (
                  :remainingStock = FALSE OR
                  (grt.quantity - COALESCE(r.usedQuantity, 0)) > 0
              )
            """)
    Stream<GrTransactionDTO> getListBy(
            @Param("cid") Long cid,
            @Param("suppliers") Set<String> suppliers,
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            @Param("fromDocumentDate") Instant fromDocumentDate,
            @Param("toDocumentDate") Instant toDocumentDate,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.GrTransactionDTO(
                grt.id, grt.code, grt.headerId, grt.headerCode, pot.refHeaderCode,
                grt.refId, grt.refCode, grt.refHeaderCode, poh.supplier,
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, pot.unit, pot.taxType, pot.orgId, grt.location, grt.quantity, COALESCE(r.usedQuantity, 0),
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
            LEFT JOIN (
                SELECT ru.sourceTransId AS sid,
                       SUM(ru.quantity) AS usedQuantity
                FROM RefUsage ru
                WHERE ru.sourceType = 'GR' AND ru.targetType = 'INVOICE_AP'
                GROUP BY ru.sourceTransId
            ) r ON r.sid = grt.id
            WHERE refGrt.companyId = :cid
              AND grh.refCode IS NOT NULL
              AND ('#' IN (:suppliers) OR poh.supplier IN (:suppliers))
              AND ('#' IN :poHeaderCodes OR poh.code IN :poHeaderCodes)
              AND (
                  :remainingStock = FALSE OR
                  (grt.quantity - COALESCE(r.usedQuantity, 0)) > 0
              )
            """)
    Stream<GrTransactionDTO> getRefGrList(
            @Param("cid") Long cid,
            @Param("suppliers") Set<String> suppliers,
            @Param("grHeaderCodes") Set<String> grHeaderCodes,
            @Param("poHeaderCodes") Set<String> poHeaderCodes,
            @Param("fromDocumentDate") Instant fromDocumentDate,
            @Param("toDocumentDate") Instant toDocumentDate,
            @Param("remainingStock") boolean remainingStock,
            @Param("status") Integer status
    );

    Optional<GrTransaction> findByCompanyIdAndId(Long cid, Long id);

    Stream<GrTransaction> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    Stream<GrTransaction> findByCompanyIdAndCodeIn(Long cid, Set<String> codes);

    Stream<GrTransaction> findByCompanyIdAndHeaderId(Long cid, Long headerId);

    @Query("SELECT g.id FROM GrTransaction g WHERE g.companyId = :cid AND g.headerId = :headerId")
    Set<Long> findIdsByCompanyIdAndHeaderId(
            @Param("cid") Long cid,
            @Param("headerId") Long headerId
    );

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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                NEW com.xdp.po.dto.RemainingInfoDTO(
                    CAST(COALESCE(p.totalQuantity, 0) AS BigDecimal),
                    CAST(COALESCE(d.draftQuantity, 0) AS BigDecimal),
                    CAST(COALESCE(u.usedQuantity, 0) AS BigDecimal)
                ),
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN (
                SELECT  g.refId AS refId,
                        SUM(g.quantity) AS draftQuantity
                FROM GrTransaction g
                JOIN GrHeader gh ON gh.id = g.headerId
                WHERE g.companyId = :cid AND gh.status = 5
                  AND COALESCE(g.isDiscountItem, false) = false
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
                  AND COALESCE(ru.isDiscountItem, false) = false
                GROUP BY ru.sourceTransId
            ) u ON u.poTransId = grt.refId
            WHERE grt.companyId = :cid
              AND grt.headerId = :headerId
            """)
    Stream<GrTransactionDTO> getByHeaderId(@Param("cid") Long cid, @Param("headerId") Long headerId);

    @Query(
            value = """
                     WITH
                        /* 1) Lay toan bo ref_id cua Header hien tai */
                        base_gr AS (
                            SELECT DISTINCT id, ref_id
                            FROM {h-schema}gr_transaction
                            WHERE company_id = :cid
                              AND header_id = :headerId
                        ),
                    
                        /* 2) So luong Draft cua tat ca GR status=5 chi ref lien quan */
                        draft_other AS (
                            SELECT
                                grt.ref_id,
                                SUM(grt.quantity) AS other_draft_quantity
                            FROM {h-schema}gr_transaction grt
                            JOIN {h-schema}gr_header grh
                                ON grh.id = grt.header_id
                            WHERE grh.status = 5
                              AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_gr gr
                                    WHERE gr.ref_id = grt.ref_id
                                      AND gr.id <> grt.id
                                )
                            GROUP BY grt.ref_id
                        ),
                    
                        /* 3) So luong Draft cua chinh GR hien tai */
                        draft_this AS (
                            SELECT
                                grt.ref_id,
                                grt.header_id,
                                SUM(grt.quantity) AS draft_quantity
                            FROM {h-schema}gr_transaction grt
                            JOIN {h-schema}gr_header grh
                                ON grh.id = grt.header_id
                            WHERE grh.status = 5
                              AND COALESCE(grt.is_discount_item, FALSE) = FALSE
                              AND grt.header_id = :headerId
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_gr gr
                                    WHERE gr.ref_id = grt.ref_id
                                )
                            GROUP BY grt.ref_id, grt.header_id
                        ),
                    
                        /* 4) Tong USED cua PO → GR chi ref lien quan */
                        used_other AS (
                            SELECT
                                ru.source_trans_id AS ref_id,
                                SUM(ru.quantity) AS other_used_quantity
                            FROM {h-schema}ref_usage ru
                            WHERE ru.source_type = 'PO'
                              AND ru.target_type = 'GR'
                              AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_gr gr
                                    WHERE gr.id <> ru.target_trans_id
                                )
                            GROUP BY ru.source_trans_id
                        ),
                    
                        /* 5) Tong Used thuoc GR hien tai */
                        used_this AS (
                            SELECT
                                ru.source_trans_id AS ref_id,
                                ru.target_trans_id AS grt_id,
                                SUM(ru.quantity) AS used_quantity
                            FROM {h-schema}ref_usage ru
                            WHERE ru.source_type = 'PR'
                              AND ru.target_type = 'PO'
                              AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                              AND EXISTS (
                                    SELECT 1
                                    FROM base_gr gr
                                    WHERE gr.ref_id = ru.source_trans_id
                                )
                            GROUP BY ru.source_trans_id, ru.target_trans_id
                        ),
                    
                        /* 6) Tong PO Quantity chi ref lien quan */
                        po_total AS (
                            SELECT
                                pot.id AS ref_id,
                                SUM(pot.quantity) AS total_quantity
                            FROM {h-schema}gr_transaction pot
                            WHERE EXISTS (
                                    SELECT 1
                                    FROM base_gr gr
                                    WHERE gr.ref_id = pot.id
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
                        grt.item_name AS itemName,
                        CAST(null AS text) AS itemCode,
                    
                        grt.site_id AS siteId,
                        CAST(null AS text) AS siteCode,
                        grt.warehouse_id AS warehouseId,
                        CAST(null AS text) AS warehouseCode,
                        grt.org_id AS orgId,
                    
                        grt.unit AS unit,
                        grt.location AS location,
                    
                        grt.quantity AS quantity,
                        grt.used_qty_at_time AS usedQtyAtTime,
                        grt.remain_qty_at_time AS remainQtyAtTime,
                        grt.unit_cost AS unitCost,
                        grt.discount_percent AS discountPercent,
                        grt.discount AS discount,
                        grt.final_unit_cost AS finalUnitCost,
                        grt.tax_type AS taxType,
                        grt.tax_rate AS taxRate,
                        grt.tax_amount AS taxAmount,
                        grt.total_amount_after_tax AS totalAmountAfterTax,
                        grt.total_amount AS totalAmount,
                    
                        grt.description AS description,
                        grt.manufactured_at AS manufacturedAt,
                        grt.expired_at AS expiredAt,
                        grt.data AS data,
                    
                        grt.company_id AS companyId,
                        grt.create_date AS createDate,
                        grt.create_by AS createBy,
                        grt.modified_date AS modifiedDate,
                        grt.update_by AS updateBy,
                        grt.version AS version,
                        grt.status AS status,
                        grt.is_discount_item AS isDiscountItem,
                    
                        /* ---- Remaining Info ---- */                   
                        /* Tong quantity cua PO */
                        COALESCE(po.total_quantity, 0) AS totalQuantity,
                        /* Draft cua GR hien tai */
                        COALESCE(d_t.draft_quantity, 0) AS draftQuantity,
                        /* Draft tong cua GR khac */
                        COALESCE(d_o.other_draft_quantity, 0) AS otherDraftQuantity,
                        /* Used cua GR hien tai */
                        COALESCE(u_t.used_quantity, 0) AS usedQuantity,
                        /* Used tong cua GR khac */
                        COALESCE(u_o.other_used_quantity, 0) AS otherUsedQuantity
                    
                    FROM {h-schema}gr_transaction grt
                    LEFT JOIN po_total po
                           ON po.ref_id = grt.ref_id
                    LEFT JOIN draft_other d_o
                           ON d_o.ref_id = grt.ref_id
                    LEFT JOIN draft_this d_t
                           ON d_t.ref_id = grt.ref_id
                          AND d_t.header_id = grt.header_id
                    LEFT JOIN used_other u_o
                           ON u_o.ref_id = grt.ref_id
                    LEFT JOIN used_this u_t
                           ON u_t.ref_id = grt.ref_id
                          AND u_t.grt_id = grt.id
                    
                    WHERE grt.company_id = :cid
                      AND grt.header_id = :headerId;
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity, grt.unitCost,
                grt.discountPercent, grt.discount, grt.finalUnitCost,
                grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1L = :siteId OR grt.siteId = :siteId)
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
                grt.itemId, grt.itemName, grt.siteId, grt.warehouseId, grt.orgId,
                grt.unit, grt.location, grt.quantity,
                grt.unitCost, grt.totalAmount, grt.description,
                grt.companyId, grt.createDate, grt.createBy, grt.modifiedDate,
                grt.updateBy, grt.version, grt.status,
                grt.taxType, grt.taxRate, grt.taxAmount, grt.totalAmountAfterTax,
                grt.manufacturedAt, grt.expiredAt, grt.data, grt.isDiscountItem
            )
            FROM GrTransaction grt
            JOIN GrHeader grh ON grh.id = grt.headerId
            LEFT JOIN PoTransaction pot ON grt.refId = pot.id
            WHERE grt.companyId = :cid
              AND (-1L = :siteId OR grt.siteId = :siteId)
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

    @Query("""
            SELECT grh.code
            FROM GrHeader grh
            JOIN GrTransaction grt ON grt.headerId = grh.id
            WHERE grh.companyId = :cid
              AND grh.code IN :sourceCodes
              AND grh.status = 1
              AND grh.status = 1
              AND grt.id NOT IN :sourceTransIds
            GROUP BY grh.code
            """)
    Set<String> findGrHeaderCodesHasTransactionNotUsed(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes,
            @Param("sourceTransIds") Set<Long> sourceTransIds
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query(value = """
            UPDATE {h-schema}gr_transaction grt
            SET
                used_qty_at_time   = x.used,
                remain_qty_at_time = x.remain
            FROM (
                SELECT
                    grt.id AS grt_id,
                    COALESCE(SUM(ru.quantity), 0) AS used,
                    pot.quantity - COALESCE(SUM(ru.quantity), 0) AS remain
                FROM {h-schema}gr_header grh
                JOIN {h-schema}gr_transaction grt
                    ON grt.header_id = grh.id
                JOIN {h-schema}po_transaction pot
                    ON pot.id = grt.ref_id
                LEFT JOIN {h-schema}ref_usage ru
                    ON ru.source_type = 'PO' AND ru.target_type = 'GR'
                    AND ru.source_code = grt.ref_header_code
                    AND ru.source_trans_id = grt.ref_id
                    AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                WHERE grh.status = 5
                  AND grh.company_id = :cid
                  AND grt.ref_header_code IN (:refHeaderCodes)
                GROUP BY grt.id, pot.quantity
            ) x
            WHERE grt.id = x.grt_id
            """,
            nativeQuery = true)
    int updateUsedRemainQtyAtTime(
            @Param("cid") Long cid,
            @Param("refHeaderCodes") Set<String> refHeaderCodes
    );

    @Modifying
    @Transactional
    @Query("""
                UPDATE GrTransaction t
                SET t.status = :status
                WHERE t.companyId = :companyId
                   AND t.headerId = :headerId
            """)
    int updateStatus(
            @Param("companyId") Long companyId,
            @Param("headerId") Long headerId,
            @Param("status") Integer status
    );

    List<GrTransaction> findByHeaderIdIn(Set<Long> headerIds);

    /**
     * Migration đọc đúng tenant và dừng sớm khi không có header, tránh bind IN với collection rỗng.
     */
    default List<GrTransaction> findByCompanyIdAndHeaderIdIn(Long companyId, Set<Long> headerIds) {
        if (companyId == null || companyId <= 0 || headerIds == null || headerIds.isEmpty()) {
            return List.of();
        }
        return queryMigrationLines(companyId, headerIds);
    }

    @Query("SELECT g FROM GrTransaction g WHERE g.companyId = :cid AND g.headerId IN :ids ORDER BY g.id")
    List<GrTransaction> queryMigrationLines(@Param("cid") Long companyId, @Param("ids") Set<Long> headerIds);

    List<GrTransaction> findByCompanyIdAndRefHeaderCodeIn(Long companyId, Set<String> refHeaderCodes);

    @Query("""
            SELECT DISTINCT gt.headerCode
            FROM GrTransaction gt
            WHERE gt.companyId = :companyId
              AND gt.refHeaderCode IN :refHeaderCodes
            """)
    Set<String> findGrCodesByRefHeaderCodes(
            @Param("companyId") Long companyId,
            @Param("refHeaderCodes") Set<String> refHeaderCodes
    );

    @Query("""
            SELECT grt
            FROM GrTransaction grt
            WHERE grt.companyId = :cid
              AND grt.headerId IN :headerIds
              AND (-1 IN :itemIds OR grt.itemId IN :itemIds)
              AND (-1 IN :warehouseIds OR grt.warehouseId IN :warehouseIds)
            """)
    List<GrTransaction> findByCompanyIdAndHeaderIdInAndItemIdInAndWarehouseIdIn(
            @Param("cid") Long cid,
            @Param("headerIds") Set<Long> headerIds,
            @Param("itemIds") Set<Long> itemIds,
            @Param("warehouseIds") Set<Long> warehouseIds
    );

    @Query("""
            SELECT grt FROM GrTransaction grt
            JOIN GrHeader grh ON grt.headerId = grh.id AND grt.companyId = grh.companyId
            WHERE grt.companyId = :cid
              AND grt.refId IN :poTransactionIds
              AND grh.status = 1
            """)
    List<GrTransaction> findApprovedByPoTransactionIds(
            @Param("cid") Long cid,
            @Param("poTransactionIds") java.util.Collection<Long> poTransactionIds
    );

}
