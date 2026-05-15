package com.xdp.scm_po.sdk.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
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

    // Ngay hieu luc ty giaInstant exchangeRateEffectDate;

    // Ti gia
    Double exchangeRate;

    // Ngay yeu cau dat hangInstant orderRequestDate;

    // Ngay thuc hien dat hangInstant orderDate;

    // Ngay nhan hangInstant deliveryDate;

    // Ngay nhap hang gan nhatInstant latestGoodsReceiptDate;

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

}
