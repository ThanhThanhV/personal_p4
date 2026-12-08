package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.projection.RefUsageCloseProjection;
import com.xdp.po.dto.RefUsageDTO;
import com.xdp.po.dto.RefUsageWithSummaryDTO;
import com.xdp.po.model.RefUsage;
import com.xdp.scm_po.sdk.dto.projection.PoGrInvUsageProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface RefUsageRepo extends BaseRepo<RefUsage, Long> {

    /**
     * Mã GR bắt buộc có trong luồng thu hồi. Không đưa collection null/rỗng vào IN vì cách bind
     * phụ thuộc Hibernate/PostgreSQL. GR chưa có dòng vẫn phải kiểm usage bằng mã header.
     */
    default List<RefUsage> migrationGrUsages(Long cid, Set<String> codes, Set<Long> ids) {
        if (cid == null || cid <= 0 || codes == null || codes.isEmpty()) {
            return List.of();
        }
        // ID nghiệp vụ dương. -1 chỉ làm vế theo ID không khớp khi GR không có dòng.
        Set<Long> boundIds = ids == null || ids.isEmpty() ? Set.of(-1L) : ids;
        return queryMigrationGrUsages(cid, codes, boundIds);
    }

    // Cả hai chiều đều quan trọng: PO -> GR được giải phóng, GR -> invoice/Kho phải chặn.
    @Query("""
            SELECT u FROM RefUsage u WHERE u.companyId=:cid AND u.status=1 AND (
                (u.sourceType='GR' AND (u.sourceCode IN :codes OR u.sourceTransId IN :ids)) OR
                (u.targetType='GR' AND (u.targetCode IN :codes OR u.targetTransId IN :ids)))
            """)
    List<RefUsage> queryMigrationGrUsages(@Param("cid") Long cid, @Param("codes") Set<String> codes,
                                          @Param("ids") Set<Long> ids);

    @Query("SELECT u FROM RefUsage u WHERE u.companyId = :cid AND u.sourceType = :type AND u.sourceCode IN :codes AND u.status = :status")
    List<RefUsage> findInventoryUsage(@Param("cid") Long cid, @Param("type") String type,
                                      @Param("codes") Set<String> codes, @Param("status") Integer status);

    @Query("""
            SELECT NEW com.xdp.po.dto.RefUsageDTO(
                ru.id, ru.sourceType, ru.sourceCode, ru.sourceTransId, ru.targetType, ru.targetCode, ru.targetTransId,
                ru.quantity, ru.unit, ru.baseQuantity, ru.baseUnit, ru.status, ru.isDiscountItem
            )
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND (
                    LOWER(CONCAT(COALESCE(ru.sourceType, ''), COALESCE(ru.targetType, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' = :sourceType OR ru.sourceType = :sourceType)
              AND ('#' = :sourceCode OR ru.sourceCode = :sourceCode)
              AND (-1 = :sourceTransId OR ru.sourceTransId = :sourceTransId)
              AND ('#' = :targetType OR ru.targetType = :targetType)
              AND ('#' = :targetCode OR ru.targetCode = :targetCode)
              AND (-1 = :targetTransId OR ru.targetTransId = :targetTransId)
            """)
    Stream<RefUsageDTO> getListBy(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("sourceType") String sourceType,
            @Param("sourceCode") String sourceCode,
            @Param("sourceTransId") Long sourceTransId,
            @Param("targetType") String targetType,
            @Param("targetCode") String targetCode,
            @Param("targetTransId") Long targetTransId
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.RefUsageDTO(
                ru.id, ru.sourceType, ru.sourceCode, ru.sourceTransId, ru.targetType, ru.targetCode, ru.targetTransId,
                ru.quantity, ru.unit, ru.baseQuantity, ru.baseUnit, ru.status, ru.isDiscountItem
            )
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ('#' = :sourceType OR ru.sourceType = :sourceType)
              AND (-1 IN :sourceTransIds OR ru.sourceTransId IN :sourceTransIds)
              AND ('#' = :targetType OR ru.targetType = :targetType)
            """)
    Stream<RefUsageDTO> getListBy(
            @Param("companyId") Long companyId,
            @Param("sourceType") String sourceType,
            @Param("sourceTransIds") Set<Long> sourceTransIds,
            @Param("targetType") String targetType
    );

    @Query("""
                SELECT NEW com.xdp.po.dto.RefUsageDTO(
                    'PO',
                    pot.headerCode,
                    pot.id,
                    pot.itemId,
                    'GR',
                    grt.headerCode,
                    grt.id,
                    grt.itemId,
                    grt.quantity,
                    grt.unit
                )
                FROM GrHeader grh
                INNER JOIN GrTransaction grt ON grt.headerId = grh.id
                INNER JOIN PoHeader poh ON poh.code = grt.refHeaderCode
                INNER JOIN PoTransaction pot ON pot.id = grt.refId
                WHERE grh.companyId = :cid
                    AND (grh.code IN :headerCodes)
                    AND grh.status = 1
                    AND poh.status = 1
            """)
    Stream<RefUsageDTO> cancelRefUsageGRPO(@Param("cid") Long cid,
                                           @Param("headerCodes") Set<String> headerCodes);

    @Query("""
            SELECT NEW com.xdp.po.dto.RefUsageWithSummaryDTO(
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                prt.quantity,
                prt.unit,
                ru.targetType,
                SUM(ru.quantity),
                ru.unit,
                (prt.quantity - SUM(ru.quantity)),
                prh.status
            )
            FROM RefUsage ru
            JOIN PoHeader poh ON poh.code = ru.targetCode
            JOIN PrTransaction prt ON prt.id = ru.sourceTransId
            JOIN PrHeader prh ON prh.id = prt.headerId
            WHERE ru.companyId = :cid
              AND ru.status = 1
              AND ru.sourceType = 'PR'
              AND COALESCE(ru.isDiscountItem, false) = false
              AND ('#' IN :sourceCodes OR ru.sourceCode IN :sourceCodes)
              AND prh.status = 1
              AND poh.status = 1
            GROUP BY
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                prt.quantity,
                prt.unit,
                ru.targetType,
                ru.unit,
                prh.status
            """)
    Stream<RefUsageWithSummaryDTO> getRefUsageSummaryWithPR(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes
    );

    @Query(
            value = """
                    WITH usage_sum AS (
                        SELECT
                            ru.source_code AS source_code,
                            ru.source_type AS source_type,
                            ru.source_trans_id AS source_trans_id,
                            SUM(ru.quantity) AS used_quantity,
                            ru.unit AS unit
                        FROM {h-schema}ref_usage ru
                        JOIN {h-schema}gr_header grh
                          ON grh.code = ru.target_code
                         AND grh.company_id = ru.company_id
                        WHERE ru.company_id = :cid
                          AND ru.source_type = 'PO'
                          AND ru.target_type = 'GR'
                          AND ru.status = 1
                          AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                          AND grh.status = 1
                          AND ('#' IN (:sourceCodes) OR ru.source_code IN (:sourceCodes))
                        GROUP BY
                            ru.source_code,
                            ru.source_type,
                            ru.source_trans_id,
                            ru.unit
                    ),
                    po_line AS (
                        SELECT
                            us.source_code,
                            us.source_type,
                            us.source_trans_id,
                            us.unit,

                            pot.quantity AS source_quantity,
                            us.used_quantity,

                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'type',
                                    ''
                                ),
                                poh.tolerance_type,
                                'limited'
                            ) AS tolerance_type,

                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'rate',
                                    ''
                                )::numeric,
                                poh.tolerance_rate,
                                0
                            ) AS tolerance_rate,

                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'maxQuantity',
                                    ''
                                )::double precision,
                                CASE
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'unlimited'
                                        THEN NULL

                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        poh.tolerance_type,
                                        'limited'
                                    ) = 'over_delivery'
                                        THEN pot.quantity * (
                                            1 + (
                                                COALESCE(
                                                    NULLIF(
                                                        COALESCE(NULLIF(pot.data, '')::jsonb, '{}'::jsonb)
                                                            -> 'toleranceConfig' ->> 'rate',
                                                        ''
                                                    )::double precision,
                                                    poh.tolerance_rate,
                                                    0
                                                ) / 100
                                            )
                                        )

                                    ELSE pot.quantity
                                END
                            ) AS max_allowed_quantity

                        FROM usage_sum us
                        JOIN {h-schema}po_transaction pot
                          ON pot.id = us.source_trans_id
                        JOIN {h-schema}po_header poh
                          ON poh.id = pot.header_id
                         AND poh.company_id = pot.company_id
                        WHERE pot.company_id = :cid
                          AND poh.status = 1
                    )

                    SELECT
                        pl.source_type AS sourceType,
                        pl.source_code AS sourceCode,
                        pl.source_trans_id AS sourceTransId,
                        pl.unit AS unit,
                        pl.tolerance_type AS toleranceType,
                        pl.tolerance_rate AS toleranceRate,

                        pl.source_quantity AS sourceQuantity,
                        pl.used_quantity AS usedQuantity,
                        pl.max_allowed_quantity AS maxAllowedQuantity,

                        CASE
                            WHEN pl.tolerance_type = 'unlimited'
                                THEN 999999999999
                            ELSE
                                pl.max_allowed_quantity - pl.used_quantity
                        END AS remainQuantity
                    FROM po_line pl
                    """,
            nativeQuery = true
    )
    Stream<RefUsageCloseProjection> getRefUsageCloseSummaryWithPO(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.RefUsageWithSummaryDTO(
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                pot.quantity,
                pot.unit,
                ru.targetType,
                SUM(ru.quantity),
                ru.unit,
                (pot.quantity - SUM(ru.quantity)),
                poh.status,
                poh.toleranceType,
                poh.toleranceRate
            )
            FROM RefUsage ru
            JOIN GrHeader grh ON grh.code = ru.targetCode
            JOIN PoTransaction pot ON pot.id = ru.sourceTransId
            JOIN PoHeader poh ON poh.id = pot.headerId
            WHERE ru.companyId = :cid
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND COALESCE(ru.isDiscountItem, false) = false
              AND ('#' IN :sourceCodes OR ru.sourceCode IN :sourceCodes)
              AND grh.status = 1
              AND poh.status = 1
            GROUP BY
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                pot.quantity,
                pot.unit,
                ru.targetType,
                ru.unit,
                poh.status,
                poh.toleranceType,
                poh.toleranceRate
            """)
    Stream<RefUsageWithSummaryDTO> getRefUsageSummaryWithPO(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.RefUsageWithSummaryDTO(
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                grt.quantity,
                grt.unit,
                ru.targetType,
                SUM(ru.quantity),
                ru.unit,
                (grt.quantity - SUM(ru.quantity)),
                grh.status
            )
            FROM RefUsage ru
            JOIN GrHeader grh
                ON grh.companyId = ru.companyId
               AND grh.code = ru.sourceCode
            JOIN GrTransaction grt
                ON grt.companyId = ru.companyId
               AND grt.id = ru.sourceTransId
               AND grt.headerId = grh.id
            WHERE ru.companyId = :cid
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.targetType = 'INVOICE_AP'
              AND ('#' IN :sourceCodes OR ru.sourceCode IN :sourceCodes)
              AND grh.status = 1
            GROUP BY
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                grt.quantity,
                grt.unit,
                ru.targetType,
                ru.unit,
                grh.status
            """)
    Stream<RefUsageWithSummaryDTO> getRefUsageSummaryWithGRAndAP(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.RefUsageWithSummaryDTO(
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                prt.quantity,
                prt.unit,
                ru.targetType,
                SUM(ru.quantity),
                ru.unit,
                (prt.quantity - SUM(ru.quantity)),
                prh.status
            )
            FROM RefUsage ru
            JOIN PoHeader poh ON poh.code = ru.targetCode
            JOIN PrTransaction prt ON prt.id = ru.sourceTransId
            JOIN PrHeader prh ON prh.id = prt.headerId
            WHERE ru.companyId = :cid
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.targetType = 'INVOICE_AP'
              AND ('#' IN :sourceCodes OR ru.sourceCode IN :sourceCodes)
              AND prh.status = 1
              AND poh.status = 1
            GROUP BY
                ru.sourceType,
                ru.sourceCode,
                ru.sourceTransId,
                prt.quantity,
                prt.unit,
                ru.targetType,
                ru.unit,
                prh.status
            """)
    Stream<RefUsageWithSummaryDTO> getRefUsageSummaryWithAPAndGR(
            @Param("cid") Long cid,
            @Param("sourceCodes") Set<String> sourceCodes
    );

    @Query("""
                SELECT ru
                FROM RefUsage ru
                WHERE ru.companyId = :cid
                  AND ru.status = 1
                  AND CONCAT(
                        COALESCE(ru.sourceType, ''), '#',
                        COALESCE(ru.sourceCode, ''), '#',
                        COALESCE(str(ru.sourceTransId), ''), '#',
                        COALESCE(ru.targetType, ''), '#',
                        COALESCE(ru.targetCode, ''), '#',
                        COALESCE(str(ru.targetTransId), '')
                  ) IN :keys
            """)
    Stream<RefUsage> findByKeys(
            @Param("cid") Long cid,
            @Param("keys") Set<String> keys
    );

    @Query("""
                SELECT ru
                FROM RefUsage ru
                WHERE ru.companyId = :cid
                    AND (-1 = :status OR ru.status = :status)
                    AND CONCAT(ru.sourceType, '#', ru.sourceCode, '#', ru.sourceTransId, '#', ru.targetType) IN :keys
            """)
    Stream<RefUsage> findByUsedSources(
            @Param("cid") Long cid, @Param("keys") Set<String> keys, @Param("status") Integer status
    );

    @Query("""
            SELECT ru
            FROM RefUsage ru
            WHERE ru.companyId = :cid
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'REQ-GR'
              AND ru.sourceTransId IN :sourceTransIds
            """)
    List<RefUsage> findActivePoReqGrUsages(
            @Param("cid") Long cid,
            @Param("sourceTransIds") Set<Long> sourceTransIds
    );

    @Query("""
                SELECT ru
                FROM RefUsage ru
                WHERE ru.companyId = :cid
                    AND CONCAT(
                            ru.sourceType, '#', ru.sourceCode, '#', ru.sourceTransId, '#',
                            ru.targetType, '#', ru.targetCode, '#', ru.targetTransId
                      ) IN (:keys)
            """)
    Stream<RefUsage> findExistingUsageKeys(
            @Param("cid") Long cid, @Param("keys") Set<String> keys
    );

    @Query(
            value = """
                    WITH affected_po AS (
                        SELECT DISTINCT
                            gt.company_id,
                            gt.ref_header_code AS po_header_code,
                            gt.ref_id AS po_transaction_id
                        FROM {h-schema}gr_transaction gt
                        JOIN {h-schema}gr_header gh
                          ON gh.company_id = gt.company_id
                         AND gh.id = gt.header_id
                        WHERE gt.company_id = :cid
                          AND gh.code IN (:grHeaderCodes)
                          AND gt.ref_id IS NOT NULL
                    ),
                    po_gr_sum AS (
                        SELECT
                            ap.company_id,
                            ap.po_header_code,
                            ap.po_transaction_id,
                            SUM(COALESCE(ru.base_quantity, 0)) AS gr_quantity,
                            MAX(ru.base_unit) AS gr_unit
                        FROM affected_po ap
                        JOIN {h-schema}ref_usage ru
                          ON ru.company_id = ap.company_id
                         AND ru.source_code = ap.po_header_code
                         AND ru.source_trans_id = ap.po_transaction_id
                         AND ru.source_type = 'PO'
                         AND ru.target_type = 'GR'
                         AND ru.status = 1
                         AND COALESCE(ru.is_discount_item, FALSE) = FALSE
                        GROUP BY
                            ap.company_id,
                            ap.po_header_code,
                            ap.po_transaction_id
                    ),
                    gr_inv_sum AS (
                        SELECT
                            ap.company_id,
                            ap.po_header_code,
                            ap.po_transaction_id,
                            SUM(COALESCE(gi.base_quantity, 0)) AS inv_quantity,
                            MAX(gi.base_unit) AS inv_unit
                        FROM affected_po ap
                        JOIN {h-schema}ref_usage pg
                          ON pg.company_id = ap.company_id
                         AND pg.source_code = ap.po_header_code
                         AND pg.source_trans_id = ap.po_transaction_id
                         AND pg.source_type = 'PO'
                         AND pg.target_type = 'GR'
                         AND pg.status = 1
                        LEFT JOIN {h-schema}ref_usage gi
                          ON gi.company_id = pg.company_id
                         AND gi.source_type = 'GR'
                         AND gi.target_type = 'INV-GR'
                         AND gi.source_code = pg.target_code
                         AND gi.source_trans_id = pg.target_trans_id
                         AND gi.status = 1
                        GROUP BY
                            ap.company_id,
                            ap.po_header_code,
                            ap.po_transaction_id
                    ),
                    po_with_tolerance AS (
                        SELECT
                            ap.company_id,
                            ap.po_header_code,
                            ap.po_transaction_id,

                            pt.item_id,
                            pt.site_id,
                            pt.warehouse_id,
                            pt.unit,
                            pt.quantity,

                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pt.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'type',
                                    ''
                                ),
                                ph.tolerance_type,
                                'limited'
                            ) AS tolerance_type,

                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pt.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'rate',
                                    ''
                                )::numeric,
                                ph.tolerance_rate,
                                0
                            ) AS tolerance_rate,

                            COALESCE(
                                NULLIF(
                                    COALESCE(NULLIF(pt.data, '')::jsonb, '{}'::jsonb)
                                        -> 'toleranceConfig' ->> 'maxQuantity',
                                    ''
                                )::double precision,
                                CASE
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pt.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        ph.tolerance_type,
                                        'limited'
                                    ) = 'unlimited'
                                        THEN NULL
                                    WHEN COALESCE(
                                        NULLIF(
                                            COALESCE(NULLIF(pt.data, '')::jsonb, '{}'::jsonb)
                                                -> 'toleranceConfig' ->> 'type',
                                            ''
                                        ),
                                        ph.tolerance_type,
                                        'limited'
                                    ) = 'over_delivery'
                                        THEN pt.quantity * (
                                            1 + (
                                                COALESCE(
                                                    NULLIF(
                                                        COALESCE(NULLIF(pt.data, '')::jsonb, '{}'::jsonb)
                                                            -> 'toleranceConfig' ->> 'rate',
                                                        ''
                                                    )::double precision,
                                                    ph.tolerance_rate,
                                                    0
                                                ) / 100
                                            )
                                        )
                                    ELSE pt.quantity
                                END
                            ) AS max_allowed_quantity

                        FROM affected_po ap
                        JOIN {h-schema}po_transaction pt
                          ON pt.company_id = ap.company_id
                         AND pt.id = ap.po_transaction_id
                        JOIN {h-schema}po_header ph
                          ON ph.company_id = pt.company_id
                         AND ph.id = pt.header_id
                    )
                    SELECT
                        pwt.tolerance_type AS toleranceType,
                        pwt.tolerance_rate AS toleranceRate,

                        pwt.po_header_code AS poHeaderCode,
                        pwt.po_transaction_id AS poTransactionId,

                        pwt.item_id AS poItemId,
                        pwt.site_id AS poSiteId,
                        pwt.warehouse_id AS poWarehouseId,
                        pwt.unit AS poUnit,
                        pwt.quantity AS poQuantity,
                        pwt.max_allowed_quantity AS poMaxAllowedQuantity,

                        CASE
                            WHEN pwt.tolerance_type = 'unlimited' THEN NULL
                            ELSE pwt.max_allowed_quantity - COALESCE(pgs.gr_quantity, 0)
                        END AS poRemainingQuantity,

                        COALESCE(pgs.gr_quantity, 0) AS grQuantity,
                        pgs.gr_unit AS grUnit,

                        COALESCE(gis.inv_quantity, 0) AS invQuantity,
                        gis.inv_unit AS invUnit
                    FROM po_with_tolerance pwt
                    LEFT JOIN po_gr_sum pgs
                      ON pgs.company_id = pwt.company_id
                     AND pgs.po_header_code = pwt.po_header_code
                     AND pgs.po_transaction_id = pwt.po_transaction_id
                    LEFT JOIN gr_inv_sum gis
                      ON gis.company_id = pwt.company_id
                     AND gis.po_header_code = pwt.po_header_code
                     AND gis.po_transaction_id = pwt.po_transaction_id
                    ORDER BY pwt.po_transaction_id
                    """,
            nativeQuery = true
    )
    Stream<PoGrInvUsageProjection> findPoGrInvData(
            @Param("cid") Long cid,
            @Param("grHeaderCodes") Set<String> grHeaderCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.targetType = :targetType
              AND ru.targetCode IN :targetCodes
            """)
    Set<String> findGrCodesByTargetCodes(
            @Param("companyId") Long companyId,
            @Param("targetType") String targetType,
            @Param("targetCodes") Set<String> targetCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode, ru.targetType, ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.sourceCode IN :grCodes
              AND ru.targetType IN ('INV-GR', 'INVOICE_AP')
            """)
    List<Object[]> findRefCodesByGrCodes(
            @Param("companyId") Long companyId,
            @Param("grCodes") Set<String> grCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode, ru.targetType, ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.sourceCode IN :poCodes
              AND ru.targetType IN ('GR', 'INVOICE_AP', 'INV-GR')
            """)
    List<Object[]> findDirectRefsByPoCodes(
            @Param("companyId") Long companyId,
            @Param("poCodes") Set<String> poCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'GR'
              AND ru.targetCode IN :grCodes
            """)
    Set<String> findPoCodesByGrCodes(
            @Param("companyId") Long companyId,
            @Param("grCodes") Set<String> grCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'INVOICE_AP'
              AND ru.targetCode IN :invoiceDocNos
            """)
    Set<String> findPoCodesByInvoiceDocNos(
            @Param("companyId") Long companyId,
            @Param("invoiceDocNos") Set<String> invoiceDocNos
    );


    @Query("""
            SELECT DISTINCT ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'GR'
              AND (:keyword = '#' OR LOWER(ru.targetCode) LIKE CONCAT('%', LOWER(:keyword), '%'))
            ORDER BY ru.targetCode ASC
            """)
    List<String> suggestGrCodes(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT ruInv.targetCode
            FROM RefUsage ruInv
            WHERE ruInv.companyId = :companyId
              AND ruInv.status = 1
              AND ruInv.sourceType = 'GR'
              AND ruInv.targetType = 'INV-GR'
              AND (:keyword = '#' OR LOWER(ruInv.targetCode) LIKE CONCAT('%', LOWER(:keyword), '%'))
              AND EXISTS (
                  SELECT 1 FROM RefUsage ruPo
                  WHERE ruPo.companyId = :companyId
                    AND ruPo.status = 1
                    AND ruPo.sourceType = 'PO'
                    AND ruPo.targetType = 'GR'
                    AND ruPo.targetCode = ruInv.sourceCode
              )
            ORDER BY ruInv.targetCode ASC
            """)
    List<String> suggestInvCodes(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.targetType = 'INVOICE_AP'
              AND (:keyword = '#' OR LOWER(ru.targetCode) LIKE CONCAT('%', LOWER(:keyword), '%'))
              AND (
                  ru.sourceType = 'PO'
                  OR (
                      ru.sourceType = 'GR'
                      AND EXISTS (
                          SELECT 1 FROM RefUsage ruPo
                          WHERE ruPo.companyId = :companyId
                            AND ruPo.status = 1
                            AND ruPo.sourceType = 'PO'
                            AND ruPo.targetType = 'GR'
                            AND ruPo.targetCode = ru.sourceCode
                      )
                  )
              )
            ORDER BY ru.targetCode ASC
            """)
    List<String> suggestInvoiceDocNos(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            Pageable pageable
    );


    @Query("""
            SELECT DISTINCT ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.targetType = 'INV-GR'
              AND (:keyword = '#' OR LOWER(ru.targetCode) LIKE CONCAT('%', LOWER(:keyword), '%'))
            ORDER BY ru.targetCode ASC
            """)
    List<String> suggestInvCodesForGr(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.targetType = 'INVOICE_AP'
              AND (:keyword = '#' OR LOWER(ru.targetCode) LIKE CONCAT('%', LOWER(:keyword), '%'))
            ORDER BY ru.targetCode ASC
            """)
    List<String> suggestInvoiceDocNosForGr(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    @Query("""
            SELECT DISTINCT ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'GR'
              AND ru.sourceCode IN :poCodes
            """)
    Set<String> findGrCodesByPoCodes(
            @Param("companyId") Long companyId,
            @Param("poCodes") Set<String> poCodes
    );

    @Query("""
            SELECT DISTINCT ru.targetCode, ru.sourceCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'GR'
              AND ru.targetCode IN :grCodes
            """)
    List<Object[]> findGrAndPoCodesByGrCodes(
            @Param("companyId") Long companyId,
            @Param("grCodes") Set<String> grCodes
    );

    @Query("""
            SELECT DISTINCT gt.headerCode, gt.refHeaderCode
            FROM GrTransaction gt
            WHERE gt.companyId = :companyId
              AND gt.headerCode IN :grCodes
              AND gt.refHeaderCode IS NOT NULL
              AND gt.refHeaderCode <> ''
            """)
    List<Object[]> findGrAndPoCodesFromTransactions(
            @Param("companyId") Long companyId,
            @Param("grCodes") Set<String> grCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode, ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.sourceCode IN :poCodes
              AND ru.targetType = 'INVOICE_AP'
            """)
    List<Object[]> findPoInvoiceRefsByPoCodes(
            @Param("companyId") Long companyId,
            @Param("poCodes") Set<String> poCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'GR'
              AND (:keyword = '#' OR LOWER(ru.sourceCode) LIKE CONCAT('%', LOWER(:keyword), '%'))
            ORDER BY ru.sourceCode ASC
            """)
    List<String> suggestPoCodesForGr(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            Pageable pageable
    );


    @Query("""
            SELECT DISTINCT ru.targetCode, ru.sourceType, ru.sourceCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.targetType = 'INVOICE_AP'
              AND ru.targetCode IN :docNos
            """)
    List<Object[]> findSourceRefsByInvoiceDocNos(
            @Param("companyId") Long companyId,
            @Param("docNos") java.util.Collection<String> docNos
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode, ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.targetType = 'INVOICE_AP'
              AND ru.sourceCode IN :grCodes
            """)
    List<Object[]> findInvoicesByGrCodes(
            @Param("companyId") Long companyId,
            @Param("grCodes") java.util.Collection<String> grCodes
    );

    @Query("""
            SELECT DISTINCT ru.sourceCode, ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'GR'
              AND ru.targetType = 'INV-GR'
              AND ru.targetCode IN :invCodes
            """)
    List<Object[]> findGrCodesByInvCodes(
            @Param("companyId") Long companyId,
            @Param("invCodes") java.util.Collection<String> invCodes
    );


    @Query("""
            SELECT DISTINCT ru.sourceCode, ru.targetCode
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
              AND ru.status = 1
              AND ru.sourceType = 'PO'
              AND ru.targetType = 'INVOICE_AP'
              AND ru.sourceCode IN :poCodes
            """)
    List<Object[]> findInvoicesByPoCodes(
            @Param("companyId") Long companyId,
            @Param("poCodes") java.util.Collection<String> poCodes
    );

}
