package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.model.Quotation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface QuotationRepo extends BaseRepo<Quotation, Long> {

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDTO(
                qt.id, qt.code, qt.supplier, qt.currency, qt.exchangeRate,
                qt.expiredDate, qt.leadTime, qt.paymentTerm, qt.totalAmount,
                qt.description, qt.responsibleId, qt.processInstanceId, qt.state,
                qt.companyId, qt.createDate, qt.createBy, qt.modifiedDate,
                qt.updateBy, qt.version, qt.status
            )
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND (
                   LOWER(CONCAT(
                       COALESCE(qt.code, ''),
                       COALESCE(qt.supplier, '')
                   )) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR :keyword = '#'
              )
              AND (qt.expiredDate >= COALESCE(:fromExpiredDate, qt.expiredDate))
              AND (qt.expiredDate <= COALESCE(:toExpiredDate, qt.expiredDate))
              AND ('#' IN :suppliers OR qt.supplier IN :suppliers)
              AND (-1 IN :statuses OR qt.status IN :statuses)
              AND (
                 (:statusWork = -1)
                 OR
                 (
                     :statusWork <> -1
                     AND (
                         (:statusWork = 0 AND qt.createBy = :uid)
                         OR (
                             :statusWork IN (1, 2)
                             AND EXISTS (
                                 SELECT 1
                                 FROM WorkflowActivity wa
                                 JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                                 WHERE wa.companyId = :cid
                                   AND wa.workflowProcessInstanceId = qt.processInstanceId
                                   AND wt.responsibleId = :uid
                                   AND (
                                       (:statusWork = 1 AND wt.status = 0)
                                       OR (:statusWork = 2 AND wt.status IN (1, 3))
                                   )
                             )
                         )
                     )
                 )
             )
            ORDER BY qt.createDate DESC
            """)
    Page<QuotationDTO> search(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("fromExpiredDate") Instant fromExpiredDate,
            @Param("toExpiredDate") Instant toExpiredDate,
            @Param("statuses") Set<Integer> statuses,
            @Param("statusWork") Integer statusWork,
            Pageable pageable
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDTO(
                qt.id, qt.code, qt.supplier, qt.currency, qt.exchangeRate,
                qt.expiredDate, qt.leadTime, qt.paymentTerm, qt.totalAmount,
                qt.description, qt.responsibleId, qt.processInstanceId, qt.state,
                qt.companyId, qt.createDate, qt.createBy, qt.modifiedDate,
                qt.updateBy, qt.version, qt.status
            )
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND (
                   LOWER(CONCAT(
                       COALESCE(qt.code, ''),
                       COALESCE(qt.supplier, '')
                   )) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR :keyword = '#'
              )
              AND (qt.expiredDate >= COALESCE(:fromExpiredDate, qt.expiredDate))
              AND (qt.expiredDate <= COALESCE(:toExpiredDate, qt.expiredDate))
              AND ('#' IN :suppliers OR qt.supplier IN :suppliers)
              AND (-1 IN :statuses OR qt.status IN :statuses)
              AND (
                 (:statusWork = -1)
                 OR
                 (
                     :statusWork <> -1
                     AND (
                         (:statusWork = 0 AND qt.createBy = :uid)
                         OR (
                             :statusWork IN (1, 2)
                             AND EXISTS (
                                 SELECT 1
                                 FROM WorkflowActivity wa
                                 JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                                 WHERE wa.companyId = :cid
                                   AND wa.workflowProcessInstanceId = qt.processInstanceId
                                   AND wt.responsibleId = :uid
                                   AND (
                                       (:statusWork = 1 AND wt.status = 0)
                                       OR (:statusWork = 2 AND wt.status IN (1, 3))
                                   )
                             )
                         )
                     )
                 )
             )
            ORDER BY qt.createDate DESC
            """)
    Stream<QuotationDTO> list(
            @Param("cid") Long cid,
            @Param("uid") String uid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("fromExpiredDate") Instant fromExpiredDate,
            @Param("toExpiredDate") Instant toExpiredDate,
            @Param("statuses") Set<Integer> statuses,
            @Param("statusWork") Integer statusWork
    );

    @Query("""
                SELECT
                    COUNT(
                       (qt.createBy = :uid)
                       OR (EXISTS (
                                    SELECT 1
                                    FROM WorkflowActivity wa
                                    JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                                    WHERE wa.companyId = :cid
                                        AND wa.workflowProcessInstanceId = qt.processInstanceId
                                        AND wt.responsibleId = :uid)
                       )) AS countAll,
                    SUM(
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM WorkflowActivity wa
                            JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                            WHERE wa.companyId = :cid
                                AND wa.workflowProcessInstanceId = qt.processInstanceId
                                AND wt.responsibleId = :uid
                                AND wt.status = 0
                        ) THEN 1 ELSE 0 END
                    ) AS countPending,
                    SUM(
                        CASE WHEN EXISTS (
                            SELECT 1
                            FROM WorkflowActivity wa
                            JOIN WorkflowTask wt ON wt.workflowActivityId = wa.id
                            WHERE wa.companyId = :cid
                                AND wa.workflowProcessInstanceId = qt.processInstanceId
                                AND wt.responsibleId = :uid
                                AND wt.status IN (1, 3)
                        ) THEN 1 ELSE 0 END
                    ) AS countApproved,
                    SUM(
                        CASE WHEN qt.createBy = :uid THEN 1 ELSE 0 END
                    ) AS countRequest
                        
                FROM Quotation qt
                WHERE qt.companyId = :cid
            """)
    TaskCountResponse countTaskSummary(
            @Param("cid") Long cid,
            @Param("uid") String uid
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDTO(
                qt.id, qt.code, qt.supplier, qt.currency, qt.exchangeRate,
                qt.expiredDate, qt.leadTime, qt.paymentTerm, qt.totalAmount,
                qt.description, qt.responsibleId, qt.processInstanceId, qt.state,
                qt.companyId, qt.createDate, qt.createBy, qt.modifiedDate,
                qt.updateBy, qt.version, qt.status
            )
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND (
                   LOWER(CONCAT(
                       COALESCE(qt.code, ''),
                       COALESCE(qt.supplier, '')
                   )) LIKE CONCAT('%', LOWER(:keyword), '%')
                   OR :keyword = '#'
              )
              AND ('#' IN :suppliers OR qt.supplier IN :suppliers)
              AND (qt.expiredDate >= COALESCE(:fromExpiredDate, qt.expiredDate))
              AND (qt.expiredDate <= COALESCE(:toExpiredDate, qt.expiredDate))
              AND (-1 IN :statuses OR qt.status IN :statuses)
            ORDER BY qt.createDate DESC
            """)
    Stream<QuotationDTO> getList(
            @Param("cid") Long cid,
            @Param("keyword") String keyword,
            @Param("suppliers") Set<String> suppliers,
            @Param("fromExpiredDate") Instant fromExpiredDate,
            @Param("toExpiredDate") Instant toExpiredDate,
            @Param("statuses") Set<Integer> statuses
    );

    Optional<Quotation> findByCompanyIdAndCode(Long cid, String code);

    Optional<Quotation> findByCompanyIdAndId(Long cid, Long id);

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDTO(
                qt.id, qt.code, qt.supplier, qt.currency, qt.exchangeRate,
                qt.expiredDate, qt.leadTime, qt.paymentTerm, qt.totalAmount,
                qt.description, qt.responsibleId, qt.processInstanceId, qt.state,
                qt.companyId, qt.createDate, qt.createBy, qt.modifiedDate,
                qt.updateBy, qt.version, qt.status
            )
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND qt.id = (:id)
            """)
    Optional<QuotationDTO> getById(
            @Param("cid") Long cid,
            @Param("id") Long id
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDTO(
                qt.id, qt.code, qt.supplier, qt.currency, qt.exchangeRate,
                qt.expiredDate, qt.leadTime, qt.paymentTerm, qt.totalAmount,
                qt.description, qt.responsibleId, qt.processInstanceId, qt.state,
                qt.companyId, qt.createDate, qt.createBy, qt.modifiedDate,
                qt.updateBy, qt.version, qt.status
            )
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND qt.code = (:code)
            """)
    Optional<QuotationDTO> getByCode(
            @Param("cid") Long cid,
            @Param("code") String code
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDTO(
                qt.id, qt.code, qt.supplier, qt.currency, qt.exchangeRate,
                qt.expiredDate, qt.leadTime, qt.paymentTerm, qt.totalAmount,
                qt.description, qt.responsibleId, qt.processInstanceId, qt.state,
                qt.companyId, qt.createDate, qt.createBy, qt.modifiedDate,
                qt.updateBy, qt.version, qt.status
            )
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND qt.id IN (:ids)
            """)
    Stream<QuotationDTO> getByIds(
            @Param("cid") Long cid,
            @Param("ids") Set<Long> ids
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDTO(
                qt.id, qt.code, qt.supplier, qt.currency, qt.exchangeRate,
                qt.expiredDate, qt.leadTime, qt.paymentTerm, qt.totalAmount,
                qt.description, qt.responsibleId, qt.processInstanceId, qt.state,
                qt.companyId, qt.createDate, qt.createBy, qt.modifiedDate,
                qt.updateBy, qt.version, qt.status
            )
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND qt.code IN (:codes)
            """)
    Stream<QuotationDTO> getByCodes(
            @Param("cid") Long cid,
            @Param("codes") Set<String> codes
    );

    @Query("""
            SELECT qt
            FROM Quotation qt
            WHERE qt.companyId = :cid
              AND (qt.processInstanceId = :processInstanceId
                   OR (:processInstanceId = 0L AND qt.id = :id))
              AND (qt.id = :id
                   OR (:id = 0 AND qt.processInstanceId = :processInstanceId))
            """)
    Optional<Quotation> findByCompanyIdAndIdOrProcessInstanceId(Long cid, Long id, Long processInstanceId);

    @Transactional
    @Modifying
    @Query(
            value = """
                    WITH transaction_summary AS (
                        SELECT
                            quotation_id,
                            SUM(total_amount) AS sum_total_amount
                        FROM {h-schema}quotation_detail
                        WHERE company_id = :cid 
                            AND quotation_id IN (:quotationIds)
                        GROUP BY quotation_id
                    )
                    UPDATE {h-schema}quotation qt
                    SET total_amount = ts.sum_total_amount
                    FROM transaction_summary ts
                    WHERE qt.id = ts.quotation_id
                      and qt.company_id = :cid
                      AND qt.id IN (:quotationIds)
                    """,
            nativeQuery = true
    )
    void updateTotalAmount(@Param("cid") Long cid, @Param("quotationIds") Set<Long> quotationIds);

}
