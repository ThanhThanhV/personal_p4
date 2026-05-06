package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.RefUsageDTO;
import com.xdp.po.dto.RefUsageWithSummaryDTO;
import com.xdp.po.dto.projection.RefUsageCloseProjection;
import com.xdp.po.model.RefUsage;
import com.xdp.scm_po.sdk.dto.projection.PoGrInvProjection;
import com.xdp.scm_po.sdk.dto.projection.PoGrInvUsageProjection;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface RefUsageRepo extends BaseRepo<RefUsage, Long> {

    @Query("""
            SELECT NEW com.xdp.po.dto.RefUsageDTO(
                ru.id, ru.sourceType, ru.sourceCode, ru.sourceTransId, ru.targetType, ru.targetCode, ru.targetTransId,
                ru.quantity, ru.unit, ru.baseQuantity, ru.baseUnit, ru.status
            )
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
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
                ru.quantity, ru.unit, ru.baseQuantity, ru.baseUnit, ru.status
            )
            FROM RefUsage ru
            WHERE ru.companyId = :companyId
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
                CAST(prt.quantity - SUM(ru.quantity) AS double),
                prh.status
            )
            FROM RefUsage ru
            JOIN PoHeader poh ON poh.code = ru.targetCode
            JOIN PrTransaction prt ON prt.id = ru.sourceTransId
            JOIN PrHeader prh ON prh.id = prt.headerId
            WHERE ru.companyId = :cid
              AND ru.sourceType = 'PR'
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
                CAST(pot.quantity - SUM(ru.quantity) AS double),
                poh.status,
                poh.toleranceType,
                poh.toleranceRate
            )
            FROM RefUsage ru
            JOIN GrHeader grh ON grh.code = ru.targetCode
            JOIN PoTransaction pot ON pot.id = ru.sourceTransId
            JOIN PoHeader poh ON poh.id = pot.headerId
            WHERE ru.companyId = :cid
              AND ru.sourceType = 'PO'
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
                CAST(grt.quantity - SUM(ru.quantity) AS double),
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
                CAST(prt.quantity - SUM(ru.quantity) AS double),
                prh.status
            )
            FROM RefUsage ru
            JOIN PoHeader poh ON poh.code = ru.targetCode
            JOIN PrTransaction prt ON prt.id = ru.sourceTransId
            JOIN PrHeader prh ON prh.id = prt.headerId
            WHERE ru.companyId = :cid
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
                    AND CONCAT(
                            ru.sourceType, '#', ru.sourceCode, '#', ru.sourceTransId, '#',
                            ru.targetType, '#', ru.targetCode, '#', ru.targetTransId
                      ) IN (:keys)
            """)
    Stream<RefUsage> findExistingUsageKeys(
            @Param("cid") Long cid, @Param("keys") Set<String> keys
    );

    @Query(value = """
            WITH po_gr AS (
                SELECT
                    ru.company_id        AS companyId,
                    ru.source_code       AS poHeaderCode,
                    ru.source_trans_id   AS poTransactionId,
                    ru.target_code       AS grHeaderCode,
                    ru.target_trans_id   AS grTransactionId,
                    ru.quantity          AS grQuantity,
                    ru.unit              AS grUnit,
                    ru.base_quantity     AS grBaseQuantity,
                    ru.base_unit         AS grBaseUnit,
                    ru.create_date       AS grCreateDate
                FROM {h-schema}ref_usage ru
                WHERE ru.company_id = :cid
                  AND ru.source_type = 'PO'
                  AND ru.target_type = 'GR'
                  AND ru.target_code IN (:grHeaderCodes)
            ),
            gr_inv AS (
                SELECT
                    ru.company_id        AS companyId,
                    ru.source_code       AS grHeaderCode,
                    ru.source_trans_id   AS grTransactionId,
                    ru.target_code       AS invHeaderCode,
                    ru.target_trans_id   AS invTransactionId,
                    ru.quantity          AS invQuantity,
                    ru.unit              AS invUnit,
                    ru.base_quantity     AS invBaseQuantity,
                    ru.base_unit         AS invBaseUnit,
                    ru.create_date       AS invCreateDate
                FROM {h-schema}ref_usage ru
                WHERE ru.company_id = :cid
                  AND ru.source_type = 'GR'
                  AND ru.target_type = 'INV-GR'
                  AND ru.source_code IN (:grHeaderCodes)
            )
            SELECT
                pg.poHeaderCode      AS poHeaderCode,
                pg.poTransactionId   AS poTransactionId,
                pt.item_id           AS poItemId,
                pt.site_id           AS poSiteId,
                pt.warehouse_id      AS poWarehouseId,
                pt.unit              AS poUnit,
                pt.quantity          AS poQuantity,
                        
                pg.grHeaderCode      AS grHeaderCode,
                pg.grTransactionId   AS grTransactionId,
                pg.grQuantity        AS grQuantity,
                pg.grUnit            AS grUnit,
                pg.grBaseQuantity    AS grBaseQuantity,
                pg.grBaseUnit        AS grBaseUnit,
                pg.grCreateDate      AS grCreateDate,
                        
                gi.invHeaderCode     AS invHeaderCode,
                gi.invTransactionId  AS invTransactionId,
                gi.invQuantity       AS invQuantity,
                gi.invUnit           AS invUnit,
                gi.invBaseQuantity   AS invBaseQuantity,
                gi.invBaseUnit       AS invBaseUnit,
                gi.invCreateDate     AS invCreateDate
            FROM po_gr pg
            JOIN {h-schema}po_transaction pt
              ON pt.company_id = pg.companyId
             AND pt.id = pg.poTransactionId
            LEFT JOIN gr_inv gi
              ON gi.companyId = pg.companyId
             AND gi.grHeaderCode = pg.grHeaderCode
             AND gi.grTransactionId = pg.grTransactionId
            ORDER BY
                pg.grHeaderCode,
                pg.grTransactionId,
                pg.poTransactionId,
                gi.invTransactionId
            """, nativeQuery = true)
    Stream<PoGrInvProjection> findPoGrInvUsages(
            @Param("cid") Long cid,
            @Param("grHeaderCodes") Set<String> grHeaderCodes
    );

    @Query(value = """
             WITH affected_po AS (
                 SELECT DISTINCT
                     gt.company_id,
                     gt.ref_header_code AS po_header_code,
                     gt.ref_id          AS po_transaction_id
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
                     ru.company_id,
                     ru.source_code       AS po_header_code,
                     ru.source_trans_id   AS po_transaction_id,
                     SUM(COALESCE(ru.base_quantity, 0)) AS gr_quantity,
                     MAX(ru.base_unit)                  AS gr_unit
                     --MAX(ru.target_code)                AS gr_header_code,
                     --MAX(ru.target_trans_id)            AS gr_transaction_id
                 FROM {h-schema}ref_usage ru
                 JOIN affected_po ap
                   ON ap.company_id = ru.company_id
                  AND ap.po_header_code = ru.source_code
                  AND ap.po_transaction_id = ru.source_trans_id
                 WHERE ru.company_id = :cid
                   AND ru.source_type = 'PO'
                   AND ru.target_type = 'GR'
                   and ru.status = 1
                 GROUP BY
                     ru.company_id,
                     ru.source_code,
                     ru.source_trans_id
             ),
             gr_inv_sum AS (
                 SELECT
                     pg.company_id,
                     pg.source_code       AS po_header_code,
                     pg.source_trans_id   AS po_transaction_id,
                     SUM(COALESCE(gi.base_quantity, 0)) AS inv_quantity,
                     MAX(gi.base_unit)                  AS inv_unit
                 FROM {h-schema}ref_usage pg
                 JOIN affected_po ap
                   ON ap.company_id = pg.company_id
                  AND ap.po_header_code = pg.source_code
                  AND ap.po_transaction_id = pg.source_trans_id
                 LEFT JOIN {h-schema}ref_usage gi
                   ON gi.company_id = pg.company_id
                  AND gi.source_type = 'GR'
                  AND gi.target_type = 'INV-GR'
                  AND gi.source_code = pg.target_code
                  AND gi.source_trans_id = pg.target_trans_id
                 WHERE pg.company_id = :cid
                   AND pg.source_type = 'PO'
                   AND pg.target_type = 'GR'
                   -- AND pg.source_code in :grHeaderCodes
                 GROUP BY
                     pg.company_id,
                     pg.source_code,
                     pg.source_trans_id
             )
             SELECT
                 ap.po_header_code             AS poHeaderCode,
                 ap.po_transaction_id          AS poTransactionId,
                 
                 pt.item_id                    AS poItemId,
                 pt.site_id                    AS poSiteId,
                 pt.warehouse_id               AS poWarehouseId,
                 pt.unit                       AS poUnit,
                 pt.quantity                   AS poQuantity,
                 
                 COALESCE(pgs.gr_quantity, 0)  AS grQuantity,
                 pgs.gr_unit                   AS grUnit,
                 
                 COALESCE(gis.inv_quantity, 0) AS invQuantity,
                 gis.inv_unit                  AS invUnit
                 
             FROM affected_po ap
             JOIN {h-schema}po_transaction pt
               ON pt.company_id = ap.company_id
              AND pt.id = ap.po_transaction_id
              
             LEFT JOIN po_gr_sum pgs
               ON pgs.company_id = ap.company_id
              AND pgs.po_header_code = ap.po_header_code
              AND pgs.po_transaction_id = ap.po_transaction_id
              
             LEFT JOIN gr_inv_sum gis
               ON gis.company_id = ap.company_id
              AND gis.po_header_code = ap.po_header_code
              AND gis.po_transaction_id = ap.po_transaction_id
              
             ORDER BY ap.po_transaction_id
            """, nativeQuery = true)
    Stream<PoGrInvUsageProjection> findPoGrInvData(
            @Param("cid") Long cid,
            @Param("grHeaderCodes") Set<String> grHeaderCodes
    );

}
