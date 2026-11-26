package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;
import com.xdp.po.dto.projection.SelectInfo;
import com.xdp.scm_po.sdk.dto.response.BaseType;
import com.xdp.po.model.PurType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface PurTypeRepo extends BaseRepo<PurType, Long> {

    Optional<PurType> findByCompanyIdAndCode(Long cid, String code);

    @Query("""
            SELECT c.code FROM PurType c WHERE c.companyId = :cid AND c.code IN :codes
            """)
    List<String> getCode(@Param("cid") Long cid, @Param("codes") Set<String> codes);

    @Query("""
            SELECT c FROM PurType c WHERE c.companyId = :cid AND c.code IN :codes
            """)
    Stream<PurType> getTypeByCodes(@Param("cid") Long cid, @Param("codes") Set<String> codes);

    Optional<PurType> findByCompanyIdAndId(Long cid, Long id);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.response.BaseType(c.id, c.code, c.name, c.type, c.description, c.status)
            FROM PurType c WHERE c.companyId = :cid AND c.id IN :ids
            """)
    Stream<BaseType> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT pt
            FROM PurType pt
            WHERE pt.companyId = :cid
              AND (
                   LOWER(CONCAT(
                       COALESCE(pt.code, ''),
                       COALESCE(pt.name, '')
                   )) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR :keyword = '#'
              )
              AND (-1 = :status OR pt.status = :status)
            ORDER BY pt.createDate DESC
            """)
    Page<PurType> search(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query(value = """
            SELECT pt
            FROM PurType pt
            WHERE pt.companyId = :cid
              AND (-1 = :status OR pt.status = :status)
              AND (
                  ('#' IN :codes AND -1L IN :ids)
                  OR (pt.code IN :codes)
                  OR (pt.id IN :ids)
              )
            ORDER BY pt.createDate DESC
            """)
    List<PurType> searchByCodesOrIds(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes,
            @Param("ids") Set<Long> ids,
            @Param("status") Integer status
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PurTypeDTO(
                    pt.id, pt.code, pt.name, pt.type, pt.duration, pt.transType, pt.itemType, pt.description,
                    pt.companyId, pt.createDate, pt.createBy, pt.modifiedDate,
                    pt.updateBy, pt.version, pt.status
                )
            FROM PurType pt
            WHERE pt.companyId = :cid
              AND (pt.id IN :ids)
            """)
    Stream<PurTypeDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PurTypeDTO(
                    pt.id, pt.code, pt.name, pt.type, pt.duration, pt.transType, pt.itemType, pt.description,
                    pt.companyId, pt.createDate, pt.createBy, pt.modifiedDate,
                    pt.updateBy, pt.version, pt.status
                )
            FROM PurType pt
            WHERE pt.companyId = :cid
              AND (pt.code IN :codes)
            """)
    Stream<PurTypeDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT  pt.code AS key,
                    CONCAT(pt.code, ' - ', pt.name) AS value
            FROM PurType pt
            WHERE pt.companyId = :cid
              AND (-1 = :status OR pt.status = :status)
            """)
    Stream<SelectInfo> getListBySelect(
            @Param("cid") Long cid,
            @Param("status") Integer status
    );

    List<PurType> findByCodeInAndCompanyId(List<String> code, Long companyId);
}
