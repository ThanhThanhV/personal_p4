package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.model.PrHeader;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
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

    @Query("SELECT prh.code FROM PrHeader prh WHERE prh.companyId = :companyId AND prh.code IN :codes")
    List<String> getCode(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    @Query("SELECT prh FROM PrHeader prh WHERE prh.companyId = :companyId AND prh.code IN :codes")
    Stream<PrHeader> getPrHeaderByCodes(@Param("companyId") Long companyId, @Param("codes") Set<String> codes);

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.currency, prh.exchangeRate, prh.exchangeType,
                prh.referType, prh.referNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate, prh.paymentTerm, prh.paymentTermDay,
                prh.description, prh.responsibleId, prh.processInstanceId, prh.state,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            INNER JOIN PrTransaction prt ON prt.prHeaderId = prh.id
            LEFT JOIN PoTransaction pot ON pot.refId = prt.id
            INNER JOIN PoHeader poh ON poh.id = pot.poHeaderId
            WHERE prh.companyId = :cid
              AND (
                    LOWER(CONCAT(COALESCE(prh.code, ''), COALESCE(prh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND ('#' = :supplier OR poh.supplier = :supplier)
              AND (:remainingStock = false OR (prt.quantity - COALESCE(prt.poQuantityReceived, 0) > 0))
              AND (-1 = :status OR prh.status = :status)
            """)
    Stream<PrHeaderDTO> getList(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("supplier") String supplier,
            @Param("status") Integer status,
            @Param("remainingStock") boolean remainingStock
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.currency, prh.exchangeRate, prh.exchangeType,
                prh.referType, prh.referNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate, prh.paymentTerm, prh.paymentTermDay,
                prh.responsibleId, prh.processInstanceId, prh.state,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.id = (:id)
            """)
    Optional<PrHeaderDTO> getById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.currency, prh.exchangeRate, prh.exchangeType,
                prh.referType, prh.referNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate, prh.paymentTerm, prh.paymentTermDay,
                prh.responsibleId, prh.processInstanceId, prh.state,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.code = (:code)
            """)
    Optional<PrHeaderDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.currency, prh.exchangeRate, prh.exchangeType,
                prh.referType, prh.referNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate, prh.paymentTerm, prh.paymentTermDay,
                prh.responsibleId, prh.processInstanceId, prh.state,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.id IN (:ids)
            """)
    Stream<PrHeaderDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.currency, prh.exchangeRate, prh.exchangeType,
                prh.referType, prh.referNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate, prh.paymentTerm, prh.paymentTermDay,
                prh.responsibleId, prh.processInstanceId, prh.state,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.code IN (:codes)
            """)
    Stream<PrHeaderDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT NEW com.xdp.scm_po.sdk.dto.PrHeaderDTO(
                prh.id, prh.code, prh.name, prh.type, prh.currency, prh.exchangeRate, prh.exchangeType,
                prh.referType, prh.referNo, prh.exchangeEffectDate, prh.totalAmount, prh.baseAmount,
                prh.requestDate, prh.requester, prh.orgId, prh.empId, prh.promiseDate, prh.paymentTerm, prh.paymentTermDay,
                prh.responsibleId, prh.processInstanceId, prh.state,
                prh.companyId, prh.createDate, prh.createBy, prh.modifiedDate,
                prh.updateBy, prh.version, prh.status
            )
            FROM PrHeader prh
            WHERE prh.companyId = :cid
              AND prh.status = 1
            ORDER BY prh.createDate DESC
            """)
    Page<PrHeaderDTO> search(
            @Param("cid") Long cid,
            Pageable pageable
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
              AND ('#' IN :types OR prh.type IN :types)
              AND (:code = '#' OR prh.code LIKE %:code%)
              AND (:name = '#' OR prh.name LIKE %:name%)
              AND (prh.requestDate >= COALESCE(:fromRequestDate, prh.requestDate))
              AND (prh.requestDate <= COALESCE(:toRequestDate, prh.requestDate))
              AND (prh.promiseDate >= COALESCE(:fromPromiseDate, prh.promiseDate))
              AND (prh.promiseDate <= COALESCE(:toPromiseDate, prh.promiseDate))
              AND (-1 IN :statuses OR prh.status IN :statuses)
            ORDER BY prh.createDate DESC
            """)
    Page<PrHeader> search(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("types") Set<String> types,
            @Param("code") String code,
            @Param("name") String name,
            @Param("fromRequestDate") Date fromRequestDate,
            @Param("toRequestDate") Date toRequestDate,
            @Param("fromPromiseDate") Date fromPromiseDate,
            @Param("toPromiseDate") Date toPromiseDate,
            @Param("statuses") Set<Integer> statuses,
            Pageable pageable
    );

    @Query("""
            SELECT prh
            FROM PrHeader prh
            JOIN PrTransaction prt ON prt.prHeaderId = prh.id
            WHERE prh.companyId = :companyId
              AND (
                    LOWER(CONCAT(COALESCE(prh.code, ''), COALESCE(prh.name, '')))
                    LIKE CONCAT('%', LOWER(:keyword), '%')
                    OR :keyword = '#'
                  )
              AND (:remainingStock = false OR (prt.quantity - COALESCE(prt.poQuantityReceived, 0) > 0))
              AND (-1 = :siteId OR prt.siteId = :siteId)
              AND (prh.status = 1)
            """)
    Page<PrHeader> searchForRef(
            @Param("companyId") Long companyId,
            @Param("keyword") String keyword,
            @Param("siteId") Long siteId,
            @Param("remainingStock") boolean remainingStock,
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
