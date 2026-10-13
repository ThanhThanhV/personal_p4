package com.xdp.po.repository;

import com.xdp.po.model.GrInvSyncConfig;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Khoang hieu luc [from, to); to null la vo han. Moi query deu gioi han company. */
public interface GrInvSyncConfigRepo extends JpaRepository<GrInvSyncConfig, Long> {

    Optional<GrInvSyncConfig> findByCompanyIdAndId(Long companyId, Long id);

    Page<GrInvSyncConfig> findByCompanyIdOrderByEffectiveFromDescIdDesc(Long companyId, Pageable pageable);

    @Query("""
            SELECT c FROM GrInvSyncConfig c
            WHERE c.companyId = :cid AND c.status = :active
              AND c.effectiveFrom <= :at AND (c.effectiveTo IS NULL OR c.effectiveTo > :at)
            ORDER BY c.effectiveFrom DESC, c.id DESC
            """)
    List<GrInvSyncConfig> effective(
            @Param("cid") Long companyId,
            @Param("active") Integer active,
            @Param("at") Instant at,
            Pageable pageable
    );

    @Query("""
            SELECT c FROM GrInvSyncConfig c
            WHERE c.companyId = :cid AND c.status = :active AND c.effectiveFrom > :at
            ORDER BY c.effectiveFrom, c.id
            """)
    List<GrInvSyncConfig> next(
            @Param("cid") Long companyId,
            @Param("active") Integer active,
            @Param("at") Instant at,
            Pageable pageable
    );

    @Query("""
            SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM GrInvSyncConfig c
            WHERE c.companyId = :cid AND c.status = :active AND c.id <> :excludedId
              AND c.effectiveFrom < :until
              AND (c.effectiveTo IS NULL OR c.effectiveTo > :from)
            """)
    boolean overlapsClosed(
            @Param("cid") Long companyId,
            @Param("active") Integer active,
            @Param("excludedId") Long excludedId,
            @Param("from") Instant from,
            @Param("until") Instant until
    );

    @Query("""
            SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM GrInvSyncConfig c
            WHERE c.companyId = :cid AND c.status = :active AND c.id <> :excludedId
              AND (c.effectiveTo IS NULL OR c.effectiveTo > :from)
            """)
    boolean overlapsOpenEnded(
            @Param("cid") Long companyId,
            @Param("active") Integer active,
            @Param("excludedId") Long excludedId,
            @Param("from") Instant from
    );

    default boolean overlaps(Long companyId, Integer active, Long excludedId, Instant from, Instant until) {
        // Tach khoang mo de khong bind Instant null trong SQL PostgreSQL (? IS NULL).
        return until == null ? overlapsOpenEnded(companyId, active, excludedId, from)
                : overlapsClosed(companyId, active, excludedId, from, until);
    }
}
