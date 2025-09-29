package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.response.BasePrHeader;
import com.xdp.po.model.PrHeader;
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
public interface PrHeaderRepo extends BaseRepo<PrHeader, Long> {
    Optional<PrHeader> findByCompanyIdAndCode(Long cid, String code);

    Optional<PrHeader> findByCompanyIdAndId(Long cid, Long id);

    @Query("select h.code from PrHeader h where h.companyId = :companyId and h.code in :codes")
    List<String> getCode(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    @Query("select h from PrHeader h where h.companyId = :companyId and h.code in :codes")
    Stream<PrHeader> getPrHeaderByCodes(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    @Query("select new com.xdp.po.dto.response.BasePrHeader(h.id, h.code, h.name, h.type, h.currency, " +
            "h.exchangeRate, h.exchangeEffectDate, h.totalAmount, h.baseAmount, h.requestDate, " +
            "h.requester, h.orgId, h.promiseDate, h.description, h.status) " +
            "from PrHeader h where h.companyId = :cid and h.id in :ids")
    Stream<BasePrHeader> findByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.PrHeaderDTO(
                ph.id, ph.code, ph.name, ph.type, ph.currency, ph.exchangeRate, ph.exchangeType,
                ph.referType, ph.referNo, ph.exchangeEffectDate, ph.totalAmount, ph.baseAmount,
                ph.requestDate, ph.requester, ph.orgId, ph.promiseDate,
                ph.responsibleId, ph.processInstanceId, ph.state,
                ph.companyId, ph.createDate, ph.createBy, ph.modifiedDate,
                ph.updateBy, ph.version, ph.status
            )
            FROM PrHeader ph
            WHERE ph.companyId = :cid
              AND ph.id IN (:ids)
            """)
    Stream<PrHeaderDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT prh
            FROM PrHeader prh
            WHERE prh.companyId = :companyId
              AND (
                    LOWER(CONCAT(COALESCE(prh.code, ''), COALESCE(prh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (:type = '#' OR prh.type = :type)
              AND (:code = '#' OR prh.code LIKE %:code%)
              AND (:name = '#' OR prh.name LIKE %:name%)
              AND (:status = -1 OR prh.status = :status)
            """)
    Page<PrHeader> search(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("type") String type,
            @Param("code") String code,
            @Param("name") String name,
            @Param("status") Integer status,
            Pageable pageable
    );

    @Query("""
            SELECT prh
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND (prh.processInstanceId = :processInstanceId
                   OR (:processInstanceId = 0L AND prh.id = :id))
              AND (prh.id = :id
                   OR (:id = 0 AND prh.processInstanceId = :processInstanceId))
            """)
    Optional<PrHeader> findByCompanyIdAndIdOrProcessInstanceId(Long cid, Long id, Long processInstanceId);

}
