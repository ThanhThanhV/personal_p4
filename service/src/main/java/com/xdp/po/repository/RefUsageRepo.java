package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.RefUsage;
import com.xdp.scm_po.sdk.dto.RefUsageDTO;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface RefUsageRepo extends BaseRepo<RefUsage, Long> {

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.RefUsageDTO(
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
            SELECT NEW com.xdp.scm_po.sdk.dto.RefUsageDTO(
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

}
