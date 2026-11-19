package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Phieu dat hang
@Schema(description = "Thông tin đơn mua hàng")
public class PoHeaderDTO extends XDPBaseDTO {

    @Schema(description = "GR va INV da dung theo tung dong PO va don vi co so")
    @Builder.Default
    List<ReferenceQuantityDTO> referenceQuantities = List.of();

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    @Schema(description = "Thông tin type")
    String type;

    // Loai giao dich lay tu MD transactionType lay truong Code
    @Schema(description = "ID trans code")
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    @Schema(description = "Thông tin trans type")
    String transType;

    // Loai mua hang: Mua sắm tập trung / Bộ phận tự thực hiện (Centralized/Decentralized)
    @Schema(description = "Thông tin purchase type")
    String purchaseType;

    // Nha cung cap (Lay tu MD Category Nha cung cap)
    @Schema(description = "ID supplier")
    String supplier;

    // So hop dong
    @Schema(description = "Thông tin contract no")
    String contractNo;

    @Schema(description = "Thông tin address")
    String address;

    // To chuc mua hang (Lay tu PurOrg)
    @Schema(description = "ID pur org id")
    Long purOrgId;

    // Nhom mua hang (Lay tu PurGroup)
    @Schema(description = "ID pur group id")
    Long purGroupId;

    // Loai tien te
    @Schema(description = "Thông tin currency")
    String currency;

    // Loai ty gia (Lay tu MD Category Loai ty gia)
    @Schema(description = "ID exchange type")
    String exchangeType;

    // Ngay hieu luc ty giaInstant exchangeRateEffectDate;

    // Ti gia
    @Schema(description = "Tỷ lệ exchange rate")
    BigDecimal exchangeRate;

    // Ngay yeu cau dat hangInstant orderRequestDate;

    // Ngay thuc hien dat hangInstant orderDate;

    // Ngay nhan hangInstant deliveryDate;

    // Ngay nhap hang gan nhatInstant latestGoodsReceiptDate;

    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    @Schema(description = "ID payment term")
    String paymentTerm;

    // Dieu khoan giao hang (Lay tu Category Dieu kien giao hang)
    @Schema(description = "Thông tin delivery terms")
    String deliveryTerms;

    // Chenh lech
    @Schema(description = "Thông tin tolerance type")
    String toleranceType;

    // Chenh lech cho phep (Neu co) voi ty le
    @Schema(description = "ID tolerance rate")
    BigDecimal toleranceRate;

    // Tong gia tri da nhap hang
    @Schema(description = "Thông tin total goods receipt value")
    BigDecimal totalGoodsReceiptValue;

    // Tong tien nguyen te
    @Schema(description = "Giá trị tiền total amount")
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount  * exchangeRate
    @Schema(description = "ID base amount")
    BigDecimal baseAmount;

    // Nguoi yeu cau
    @Schema(description = "Thông tin requester")
    String requester;

    // Tinh trang don hang
    @Schema(description = "Trạng thái order status")
    String orderStatus;

    @Schema(description = "ID description")
    String description;

    // Nguoi phu trach
    @Schema(description = "ID responsible id")
    String responsibleId;

    @Schema(description = "ID loại dòng tiền", example = "1")
    Long cashflowTypeId;

    @Schema(description = "ID nhân viên mua hàng (MD Employee)", example = "1")
    Long purchaseEmployeeId;

}
