package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong Chi tiet don dat hang
@Schema(description = "Chi tiết giao dịch đơn mua hàng")
public class PoTransactionDTO {

    @Schema(description = "Một object GR/INV đã dùng của dòng PO: quantity theo đơn vị dòng, baseQuantity theo đơn vị cơ sở; chưa dùng trả 0, không gồm nháp kho", accessMode = Schema.AccessMode.READ_ONLY)
    ReferenceQuantityDTO referenceQuantity;

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "ID check id")
    Long checkId;

    @Schema(description = "Mã code")
    String code;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Schema(description = "ID header id")
    Long headerId;

    // Code don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Schema(description = "Mã header code")
    String headerCode;

    // ID tham chieu Giao dich
    @Schema(description = "ID ref id")
    Long refId;

    // Ma tham chieu Giao dich
    @Schema(description = "ID ref code")
    String refCode;

    // Ma tham chieu cua Phieu
    @Schema(description = "Mã ref header code")
    String refHeaderCode;

    @Schema(description = "ID item id")
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "ID item code")
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "Tên item name")
    String itemName;

    @Schema(description = "ID site id")
    Long siteId;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    @Schema(description = "ID site code")
    String siteCode;

    @Schema(description = "Tên site name")
    String siteName;

    @Schema(description = "ID warehouse id")
    Long warehouseId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    @Schema(description = "Mã warehouse code")
    String warehouseCode;

    @Schema(description = "Tên warehouse name")
    String warehouseName;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    @Schema(description = "ID org id")
    Long orgId;

    // OrgCode lay ngam theo du lieu cua thang PR_Header
    @Schema(description = "Mã org code")
    String orgCode;

    // Don vi tinh
    @Schema(description = "Thông tin unit")
    String unit;

    // So luong
    @Schema(description = "ID quantity")
    BigDecimal quantity;

    // So luong con lai = quantity - quantityReceived
    @Schema(description = "Số lượng quantity remain")
    BigDecimal quantityRemain;

    // Don gia
    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal unitCost;

    // Phan tram chiet khau
    @Schema(description = "Phần trăm chiết khấu")
    BigDecimal discountPercent;

    // So tien chiet khau
    @Schema(description = "Số tiền chiết khấu")
    BigDecimal discount;

    // Don gia sau cung (sau chiet khau)
    @Schema(description = "Đơn giá sau cùng")
    BigDecimal finalUnitCost;

    // Loai thue
    @Schema(description = "ID tax type")
    String taxType;

    // Ty gia thue
    @Builder.Default
    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal taxRate = BigDecimal.ZERO;

    // Gia thue
    @Schema(description = "Giá trị tiền tax amount")
    BigDecimal taxAmount;

    // Tong gia sau thue
    @Schema(description = "ID total amount after tax")
    BigDecimal totalAmountAfterTax;

    // Thanh tien = unitCost * quantity
    @Schema(description = "Giá trị tiền total amount")
    BigDecimal totalAmount;

    @Schema(description = "Đánh dấu dòng hàng khuyến mại")
    Boolean isDiscountItem;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    // Mã PO SAP (EBELN) do SAP trả về sau CREATE_PO
    @Schema(description = "Mã PO SAP (EBELN)")
    String sapPoNumber;

}
