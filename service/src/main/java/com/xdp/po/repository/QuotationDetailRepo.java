package com.xdp.po.repository;

import com.xdp.lib.repo.BaseRepo;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.model.QuotationDetail;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

@Repository
public interface QuotationDetailRepo extends BaseRepo<QuotationDetail, Long> {

    Optional<QuotationDetail> findByCompanyIdAndId(Long cid, Long id);

    Stream<QuotationDetail> findByCompanyIdAndIdIn(Long cid, Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDetailDTO(
                qtd.id, qtd.quotationId, qtd.itemId, qtd.itemCode, qtd.unit, qtd.quantity,
                qtd.unitCost, qtd.tax, qtd.discount, qtd.netPrice, qtd.totalAmount, qtd.description,
                qtd.companyId, qtd.createDate, qtd.createBy, qtd.modifiedDate,
                qtd.updateBy, qtd.version, qtd.status
            )
            FROM QuotationDetail qtd
            JOIN Quotation qt ON qt.id = qtd.quotationId
            WHERE qtd.companyId = :cid
              AND (qtd.id IN (:ids))
            """)
    Stream<QuotationDetailDTO> getByIds(@Param("cid") Long cid, @Param("ids") Set<Long> ids);

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDetailDTO(
                qtd.id, qtd.quotationId, qtd.itemId, qtd.itemCode, qtd.unit, qtd.quantity,
                qtd.unitCost, qtd.tax, qtd.discount, qtd.netPrice, qtd.totalAmount, qtd.description,
                qtd.companyId, qtd.createDate, qtd.createBy, qtd.modifiedDate,
                qtd.updateBy, qtd.version, qtd.status
            )
            FROM QuotationDetail qtd
            JOIN Quotation qt ON qt.id = qtd.quotationId
            WHERE qtd.companyId = :cid
              AND (qtd.quotationId = :quotationId)
            """)
    Stream<QuotationDetailDTO> getByQuotationId(@Param("cid") Long cid, @Param("quotationId") Long quotationId);

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDetailDTO(
                qtd.id, qtd.quotationId, qtd.itemId, qtd.itemCode, qtd.unit, qtd.quantity,
                qtd.unitCost, qtd.tax, qtd.discount, qtd.netPrice, qtd.totalAmount, qtd.description,
                qtd.companyId, qtd.createDate, qtd.createBy, qtd.modifiedDate,
                qtd.updateBy, qtd.version, qtd.status
            )
            FROM QuotationDetail qtd
            JOIN Quotation qt ON qt.id = qtd.quotationId
            WHERE qtd.companyId = :cid
              AND (qtd.quotationId IN (:quotationIds))
            """)
    Stream<QuotationDetailDTO> findByQuotationIds(
            @Param("cid") Long cid,
            @Param("quotationIds") Set<Long> quotationIds
    );

    @Query("""
            SELECT NEW com.xdp.po.dto.QuotationDetailDTO(
                qtd.id, qtd.quotationId, qtd.itemId, qtd.itemCode, qtd.unit, qtd.quantity,
                qtd.unitCost, qtd.tax, qtd.discount, qtd.netPrice, qtd.totalAmount, qtd.description,
                qtd.companyId, qtd.createDate, qtd.createBy, qtd.modifiedDate,
                qtd.updateBy, qtd.version, qtd.status
            )
            FROM QuotationDetail qtd
            JOIN Quotation qt ON qt.id = qtd.quotationId
            WHERE qtd.companyId = :cid
              AND (qtd.quotationId = :quotationId)
              AND (-1 IN :ignoreIds OR qtd.id NOT IN :ignoreIds)
            """)
    Stream<QuotationDetailDTO> getQuotationDetailDTOsBy(
            @Param("cid") Long cid,
            @Param("quotationId") Long quotationId,
            @Param("ignoreIds") Set<Long> ignoreIds
    );

    boolean existsAllByCompanyIdAndQuotationId(Long cid, Long quotationId);

}