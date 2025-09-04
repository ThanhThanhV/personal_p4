package com.xdp.po.repository;

import com.xdp.po.dto.response.BaseDeliveryTerms;
import com.xdp.po.model.DeliveryTerms;
import com.xdp.lib.repo.BaseRepo;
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
    
    Optional<DeliveryTerms> findByCompanyIdAndTypeAndCode(Long companyId, String type, String code);
    
    Optional<DeliveryTerms> findByCompanyIdAndId(Long companyId, Long id);
    
    @Query("select d.code from DeliveryTerms d where d.companyId = :companyId and d.type = :type and d.code in :codes")
    List<String> getCode(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);
    
    @Query("select d from DeliveryTerms d where d.companyId = :companyId and d.type = :type and d.code in :codes")
    Stream<DeliveryTerms> getDeliveryTermsByCodes(@Param("companyId") Long companyId, @Param("type") String type, @Param("codes") Set<String> codes);
    
    @Query("select new com.xdp.po.dto.response.BaseDeliveryTerms(d.id, d.code, d.name, d.type, d.description, d.status) " +
            "from DeliveryTerms d where d.companyId = :companyId and d.id in :ids")
    Stream<BaseDeliveryTerms> findByIds(@Param("companyId") Long companyId, @Param("ids") Set<Long> ids);
    
    @Query("select d from DeliveryTerms d where d.companyId = :companyId " +
            "and (:keyword = '#' or lower(d.code) like lower(concat('%', :keyword, '%')) " +
            "or lower(d.name) like lower(concat('%', :keyword, '%'))) " +
            "and (:status = -1 or d.status = :status) " +
            "and (:type is null or d.type = :type) " +
            "order by d.code")
    Page<DeliveryTerms> search(@Param("companyId") Long companyId, 
                               @Param("keyword") String keyword, 
                               @Param("status") Integer status,
                               @Param("type") String type,
                               Pageable pageable);
    
    @Query("select d from DeliveryTerms d where d.companyId = :companyId " +
            "and d.type = :type " +
            "and (:keyword = '#' or lower(d.code) like lower(concat('%', :keyword, '%')) " +
            "or lower(d.name) like lower(concat('%', :keyword, '%'))) " +
            "and (:status = -1 or d.status = :status) " +
            "order by d.code")
    Page<DeliveryTerms> findByType(@Param("companyId") Long companyId,
                                   @Param("type") String type,
                                   @Param("keyword") String keyword,
                                   @Param("status") Integer status,
                                   Pageable pageable);
}
