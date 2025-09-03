package com.xdp.po.repository;

import com.xdp.po.dto.response.BaseType;
import com.xdp.po.model.PurType;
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
public interface PurTypeRepo extends BaseRepo<PurType, Long> {
    Optional<PurType> findByCompanyIdAndCode(Long cid, String code);

    @Query("select c.code from PurType c where c.companyId= :companyId and c.code in :codes")
    List<String> getCode(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    @Query("select c from PurType c where c.companyId= :companyId and c.code in :codes")
    Stream<PurType> getTypeByCodes(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    Optional<PurType> findByCompanyIdAndId(Long cid, Long id);

    @Query("select new com.xdp.po.dto.response.BaseType(c.id, c.code, c.name, c.description, c.status) " +
            " from PurType c where c.companyId = :cid and c.id in :ids ")
    Stream<BaseType> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("SELECT c FROM PurType c" +
            "    WHERE c.companyId = :companyId " +
            "       AND (LOWER(CONCAT( " +
            "               COALESCE(c.code, ''), " +
            "               COALESCE(c.name, ''))) " +
            "           LIKE CONCAT('%', LOWER(:keyword), '%') OR :keyword = '#')  AND (-1 = :status OR c.status = :status) " +
            "    ORDER BY c.createDate DESC ")
    Page<PurType> findByCompanyId(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("status") Integer status,
            Pageable pageable
    );
}
