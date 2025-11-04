package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.PoHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PoHeaderRepo extends BaseRepo<PoHeader, Long> {

    @Query("""
            SELECT poh
            FROM PoHeader poh
            WHERE poh.companyId = :companyId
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
              AND (-1 IN (:statuses) OR poh.status IN :statuses)
            """)
    Page<PoHeader> search(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("transCodes") Set<String> transCodes,
            @Param("suppliers") Set<String> suppliers,
            @Param("code") String code,
            @Param("name") String name,
            @Param("statuses") Set<Integer> statuses,
            Pageable pageable
    );

    @Query("""
            SELECT poh
            FROM PoHeader poh
            JOIN PoTransaction pot ON pot.poHeaderId = poh.id
            WHERE poh.companyId = :companyId
              AND (
                    LOWER(CONCAT(COALESCE(poh.code, ''), COALESCE(poh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (:remainingStock = false OR (pot.quantity - COALESCE(pot.grQuantityReceived, 0) > 0))
              AND (poh.status = 1)
            """)
    Page<PoHeader> searchForRef(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("remainingStock") boolean remainingStock,
            Pageable pageable
    );

    Optional<PoHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<PoHeader> findByCompanyIdAndId(Long cid, Long id);

    Stream<PoHeader> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT poh
            FROM PoHeader poh
            WHERE poh.companyId = :cid
              AND (poh.processInstanceId = :processInstanceId
                   OR (:processInstanceId = 0L AND poh.id = :id))
              AND (poh.id = :id
                   OR (:id = 0 AND poh.processInstanceId = :processInstanceId))
            """)
    Optional<PoHeader> findByCompanyIdAndIdOrProcessInstanceId(Long cid, Long id, Long processInstanceId);

}
