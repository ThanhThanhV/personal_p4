package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.scm_po.sdk.dto.DeliveryTermsDTO;
import com.xdp.scm_po.sdk.dto.response.BaseDeliveryTerms;
import com.xdp.po.model.DeliveryTerms;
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
public interface DeliveryTermsRepo extends BaseRepo<DeliveryTerms, Long> {

    List<DeliveryTerms> findByCompanyIdAndTypeAndCodeIn(Long companyId, String type, Set<String> codes);

    Optional<DeliveryTerms> findByCompanyIdAndTypeAndCode(Long companyId, String type, String code);

    Optional<DeliveryTerms> findByCompanyIdAndId(Long companyId, Long id);

    @Query("""
            select d.code from DeliveryTerms d where d.companyId = :companyId and d.type = :type and d.code in :codes
            """)
    List<String> getCode(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);

    @Query("""
            select d from DeliveryTerms d where d.companyId = :companyId and d.type = :type and d.code in :codes
            """)
    Stream<DeliveryTerms> getDeliveryTermsByCodes(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);

    @Query("""
            select new com.xdp.scm_po.sdk.dto.response.BaseDeliveryTerms(d.id, d.code, d.name, d.type, d.description, d.status)
            from DeliveryTerms d where d.companyId = :companyId and d.id in :ids
            """)
    Stream<BaseDeliveryTerms> findByIds(@Param("companyId") Long companyId, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT dt
            FROM DeliveryTerms dt
            WHERE dt.companyId = :companyId
              AND (
                   :keyword = '#'
                   OR LOWER(dt.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(dt.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
              AND (:status = -1 OR dt.status = :status)
              AND (:type = '#' OR dt.type = :type)
            ORDER BY dt.code
            """)
    Page<DeliveryTerms> search(@Param("companyId") Long companyId,
                               @Param("keyword") String keyword,
                               @Param("status") Integer status,
                               @Param("type") String type,
                               Pageable pageable);

    @Query("""
            SELECT dt
            FROM DeliveryTerms dt
            WHERE dt.companyId = :companyId
              AND dt.type = :type
              AND (
                   :keyword = '#'
                   OR LOWER(dt.code) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(dt.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
              AND (:status = -1 OR dt.status = :status)
            ORDER BY dt.code
            """)
    Page<DeliveryTerms> searchByType(@Param("companyId") Long companyId,
                                     @Param("type") String type,
                                     @Param("keyword") String keyword,
                                     @Param("status") Integer status,
                                     Pageable pageable);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.DeliveryTermsDTO(
                    dt.id, dt.code, dt.name, dt.type, dt.description,
                    dt.companyId, dt.createDate, dt.createBy, dt.modifiedDate,
                    dt.updateBy, dt.version, dt.status
                )
            FROM DeliveryTerms dt
            WHERE dt.companyId = :cid
              AND (dt.code IN :codes)
            """)
    Stream<DeliveryTermsDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );
}
