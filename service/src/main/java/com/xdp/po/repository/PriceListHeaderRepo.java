package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.model.PriceListHeader;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PriceListHeaderRepo extends BaseRepo<PriceListHeader, Long> {

    Optional<PriceListHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<PriceListHeader> findByCompanyIdAndId(Long cid, Long id);

    @Query("SELECT plh.code FROM PriceListHeader plh WHERE plh.companyId = :cid AND plh.code IN :codes")
    List<String> getCode(@Param("cid") Long cid, @Param("codes") Set<String> codes);

    @Query("SELECT plh FROM PriceListHeader plh WHERE plh.companyId = :cid AND plh.code IN :codes")
    Stream<PriceListHeader> getPriceListHeaderByCodes(@Param("cid") Long cid, @Param("codes") Set<String> codes);

    @Query("""
                SELECT COUNT(plh)
                FROM PriceListHeader plh
                WHERE plh.companyId = :cid
                  AND (
                        (:supplier IS NULL AND plh.supplier IS NULL)
                        OR plh.supplier = :supplier
                      )
                  AND (:id IS NULL OR plh.id <> :id)
                  AND plh.fromEffectiveDate <= :toDate
                  AND plh.toEffectiveDate >= :fromDate
                  AND plh.status = 1
            """)
    long countOverlap(
            @Param("cid") Long cid,
            @Param("supplier") String supplier,
            @Param("fromDate") Date fromDate,
            @Param("toDate") Date toDate,
            @Param("id") Long id
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListHeaderDTO(
                plh.id, plh.code, plh.name, plh.type, plh.supplier,
                plh.fromEffectiveDate, plh.toEffectiveDate, plh.description,
                plh.companyId, plh.createDate, plh.createBy, plh.modifiedDate,
                plh.updateBy, plh.version, plh.status
            )
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.id = (:id)
            """)
    Optional<PriceListHeaderDTO> getById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListHeaderDTO(
                plh.id, plh.code, plh.name, plh.type, plh.supplier,
                plh.fromEffectiveDate, plh.toEffectiveDate, plh.description,
                plh.companyId, plh.createDate, plh.createBy, plh.modifiedDate,
                plh.updateBy, plh.version, plh.status
            )
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.code = (:code)
            """)
    Optional<PriceListHeaderDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListHeaderDTO(
                plh.id, plh.code, plh.name, plh.type, plh.supplier,
                plh.fromEffectiveDate, plh.toEffectiveDate, plh.description,
                plh.companyId, plh.createDate, plh.createBy, plh.modifiedDate,
                plh.updateBy, plh.version, plh.status
            )
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.id IN (:ids)
            """)
    Stream<PriceListHeaderDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListHeaderDTO(
                plh.id, plh.code, plh.name, plh.type, plh.supplier,
                plh.fromEffectiveDate, plh.toEffectiveDate, plh.description,
                plh.companyId, plh.createDate, plh.createBy, plh.modifiedDate,
                plh.updateBy, plh.version, plh.status
            )
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.code IN (:codes)
            """)
    Stream<PriceListHeaderDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListHeaderDTO(
                plh.id, plh.code, plh.name, plh.type, plh.supplier,
                plh.fromEffectiveDate, plh.toEffectiveDate, plh.description,
                plh.companyId, plh.createDate, plh.createBy, plh.modifiedDate,
                plh.updateBy, plh.version, plh.status
            )
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND plh.supplier IN (:codes)
              AND (-1 = :status OR plh.status = 1)
            """)
    Stream<PriceListHeaderDTO> getBySupplierCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListHeaderDTO(
                plh.id, plh.code, plh.name, plh.type, plh.supplier,
                plh.fromEffectiveDate, plh.toEffectiveDate, plh.description,
                plh.companyId, plh.createDate, plh.createBy, plh.modifiedDate,
                plh.updateBy, plh.version, plh.status
            )
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND (
                    LOWER(CONCAT(
                        COALESCE(plh.code, ''),
                        COALESCE(plh.name, '')
                    ))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
              )
              AND ('#' IN :suppliers OR plh.supplier IN :suppliers)
              AND (plh.fromEffectiveDate >= COALESCE(:fromEffectiveDate, plh.fromEffectiveDate))
              AND (plh.toEffectiveDate <= COALESCE(:toEffectiveDate, plh.toEffectiveDate))
              AND (-1 IN :statuses OR plh.status IN :statuses)
            ORDER BY plh.createDate DESC
            """)
    Page<PriceListHeaderDTO> search(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("fromEffectiveDate") Date fromEffectiveDate,
            @Param("toEffectiveDate") Date toEffectiveDate,
            @Param("statuses") Set<Integer> statuses,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.PriceListHeaderDTO(
                plh.id, plh.code, plh.name, plh.type, plh.supplier,
                plh.fromEffectiveDate, plh.toEffectiveDate, plh.description,
                plh.companyId, plh.createDate, plh.createBy, plh.modifiedDate,
                plh.updateBy, plh.version, plh.status
            )
            FROM PriceListHeader plh
            WHERE plh.companyId = :cid
              AND (
                    LOWER(CONCAT(
                        COALESCE(plh.code, ''),
                        COALESCE(plh.name, '')
                    ))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
              )
              AND ('#' IN :suppliers OR plh.supplier IN :suppliers)
              AND (plh.fromEffectiveDate >= COALESCE(:fromEffectiveDate, plh.fromEffectiveDate))
              AND (plh.toEffectiveDate <= COALESCE(:toEffectiveDate, plh.toEffectiveDate))
              AND (-1 IN :statuses OR plh.status IN :statuses)
            ORDER BY plh.createDate DESC
            """)
    Stream<PriceListHeaderDTO> list(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("fromEffectiveDate") Date fromEffectiveDate,
            @Param("toEffectiveDate") Date toEffectiveDate,
            @Param("statuses") Set<Integer> statuses
    );

}
