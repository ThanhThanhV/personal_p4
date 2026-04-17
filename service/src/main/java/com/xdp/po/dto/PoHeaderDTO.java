package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import jakarta.persistence.Column;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Phieu dat hang
public class PoHeaderDTO extends XDPBaseDTO {

    String code;

    String name;

    String type;

    // Loai giao dich lay tu MD transactionType lay truong Code
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    String transType;

    // Loai mua hang: Tap trung/Phi tap trung (Centralized/Decentralized)
    String purchaseType;

    // Bang gia
    String priceListCode;

    // Nha cung cap (Lay tu MD Category Nha cung cap)
    String supplier;

    // So hop dong
    String contractNo;

    String address;

    // To chuc mua hang (Lay tu PurOrg)
    Long purOrgId;

    // Nhom mua hang (Lay tu PurGroup)
    Long purGroupId;

    // Loai tien te
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    String exchangeType;

    // Ngay hieu luc ty gia
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date exchangeRateEffectDate;

    // Ti gia
    Double exchangeRate;

    // Ngay yeu cau dat hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date orderRequestDate;

    // Ngay thuc hien dat hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date orderDate;

    // Ngay nhan hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date deliveryDate;

    // Ngay nhap hang gan nhat
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date latestGoodsReceiptDate;

    // Ngay dong yeu cau
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date closeDate;

    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    String paymentTerm;

    // Dieu khoan giao hang (Lay tu Category Dieu kien giao hang)
    String deliveryTerms;

    // Chenh lech
    String toleranceType;

    // Chenh lech cho phep (Neu co) voi ty le
    BigDecimal toleranceRate;

    // Tong gia tri da nhap hang
    BigDecimal totalGoodsReceiptValue;

    // Tong tien nguyen te
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount  * exchangeRate
    BigDecimal baseAmount;

    // Nguoi yeu cau
    String requester;

    // Tinh trang don hang
    String orderStatus;

    String description;

    // Nguoi phu trach
    String responsibleId;

    Long processInstanceId;

    String state;

    String createByName;

    String updateByName;

    @Builder.Default
    List<PoTransactionDTO> transactions = new ArrayList<>();

    public PoHeaderDTO(
            Long id, String code, String name, String type, String transCode, String transType, String purchaseType,
            String priceListCode, String supplier, String contractNo, String address, Long purOrgId, Long purGroupId,
            String currency, String exchangeType, Date exchangeRateEffectDate, Double exchangeRate,
            Date orderRequestDate, Date orderDate, Date deliveryDate, Date latestGoodsReceiptDate, Date closeDate,
            String paymentTerm, String deliveryTerms, String toleranceType, BigDecimal toleranceRate,
            BigDecimal totalGoodsReceiptValue, BigDecimal totalAmount, BigDecimal baseAmount,
            String requester, String orderStatus, String description, String responsibleId, Long processInstanceId, String state,
            Long companyId, Date createDate, String createBy, Date modifiedDate, String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.transCode = transCode;
        this.transType = transType;
        this.purchaseType = purchaseType;
        this.priceListCode = priceListCode;
        this.supplier = supplier;
        this.contractNo = contractNo;
        this.address = address;
        this.purOrgId = purOrgId;
        this.purGroupId = purGroupId;
        this.currency = currency;
        this.exchangeType = exchangeType;
        this.exchangeRateEffectDate = exchangeRateEffectDate;
        this.exchangeRate = exchangeRate;
        this.orderRequestDate = orderRequestDate;
        this.orderDate = orderDate;
        this.deliveryDate = deliveryDate;
        this.latestGoodsReceiptDate = latestGoodsReceiptDate;
        this.closeDate = closeDate;
        this.paymentTerm = paymentTerm;
        this.deliveryTerms = deliveryTerms;
        this.toleranceType = toleranceType;
        this.toleranceRate = toleranceRate;
        this.totalGoodsReceiptValue = totalGoodsReceiptValue;
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.requester = requester;
        this.orderStatus = orderStatus;
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;

        // Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }


}
