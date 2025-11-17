package com.xdp.scm_po.sdk.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Phieu nhap kho tu PO (Goods Receipt Header)
public class GrHeaderDTO extends XDPBaseDTO {

    // Ma giao dich (La so chung tu)
    String code;

    String name;

    // Loai IN/OUT
    String type;

    String supplier;

    String refCode;

    String refType;

    // Loai giao dich lay tu MD transactionType lay truong Code
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    String transType;

    // Ngay giao dich
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date transDate;

    String transaction;

    // Ky hach toan
    String period;

    // Loai tien te
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    // Ty gia
    Double exchangeRate;

    // Ngay hieu luc ty gia
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date exchangeEffectDate;

    // Ngay chung tu
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date documentDate;

    // Ngay het han giao dich
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date expiredDate;

    // Tong gia von hang hoa
    BigDecimal totalAmount;

    Map<String, Object> description;

    // Nguoi phu trach
    String responsibleId;

    Long processInstanceId;

    String state;

    List<GrTransactionDTO> transactions;

    public GrHeaderDTO(GrTransactionDTO first, String supplier, List<GrTransactionDTO> transactions) {
        this.id = first.getGrHeaderId();
        this.code = first.getGrHeaderCode();
        this.documentDate = first.getGrHeaderDocumentDate();
        this.supplier = supplier;
        this.transactions = transactions;
    }

    public GrHeaderDTO(
            Long id, String code, String name, String type, String refCode, String refType,
            String transCode, String transType, Date transDate,
            String period, String transaction, String currency, String exchangeType, Double exchangeRate,
            Date exchangeEffectDate, Date documentDate, Date expiredDate, BigDecimal totalAmount,
            String responsibleId, Long processInstanceId, String state,
            Long companyId, Date createDate, String createBy, Date modifiedDate,
            String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.refCode = refCode;
        this.refType = refType;
        this.transCode = transCode;
        this.transType = transType;
        this.transDate = transDate;
        this.period = period;
        this.transaction = transaction;
        this.currency = currency;
        this.exchangeType = exchangeType;
        this.exchangeRate = exchangeRate;
        this.exchangeEffectDate = exchangeEffectDate;
        this.documentDate = documentDate;
        this.expiredDate = expiredDate;
        this.totalAmount = totalAmount;
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public GrHeaderDTO(
            Long id, String code, String name, String type, String refCode, String refType,
            String transCode, String transType, Date transDate,
            String period, String transaction, String currency, String exchangeType, Double exchangeRate,
            Date exchangeEffectDate, Date documentDate, Date expiredDate, BigDecimal totalAmount, Map<String, Object> description,
            String responsibleId, Long processInstanceId, String state,
            Long companyId, Date createDate, String createBy, Date modifiedDate,
            String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.refCode = refCode;
        this.refType = refType;
        this.transCode = transCode;
        this.transType = transType;
        this.transDate = transDate;
        this.period = period;
        this.transaction = transaction;
        this.currency = currency;
        this.exchangeType = exchangeType;
        this.exchangeRate = exchangeRate;
        this.exchangeEffectDate = exchangeEffectDate;
        this.documentDate = documentDate;
        this.expiredDate = expiredDate;
        this.totalAmount = totalAmount;
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
