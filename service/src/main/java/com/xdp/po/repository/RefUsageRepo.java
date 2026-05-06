package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.RefUsageDTO;
import com.xdp.po.dto.RefUsageWithSummaryDTO;
import com.xdp.po.model.RefUsage;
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

}
