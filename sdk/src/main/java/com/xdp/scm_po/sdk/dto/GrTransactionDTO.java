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
// Giao dich trong Phieu nhap kho tu PO (Goods Receipt Header)
@Schema(description = "Chi tiết giao dịch phiếu nhập kho")
public class GrTransactionDTO {

    @Schema(description = "Một object INV đã dùng riêng dòng GR: quantity theo đơn vị dòng, baseQuantity theo đơn vị cơ sở; chưa dùng trả 0, không gồm nháp kho", accessMode = Schema.AccessMode.READ_ONLY)
    ReferenceQuantityDTO referenceQuantity;

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Mã code")
    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    @Schema(description = "ID header id")
    Long headerId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    @Schema(description = "Mã header code")
    String headerCode;

    // Ma yeu cau mua hang
    @Schema(description = "Mã pr header code")
    String prHeaderCode;

    // ID tham chieu Giao dich
    @Schema(description = "ID ref id")
    Long refId;

    // Ma tham chieu Giao dich
    @Schema(description = "Mã ref code")
    String refCode;

    // Ma tham chieu cua Phieu
    @Schema(description = "Mã ref header code")
    String refHeaderCode;

    @Schema(description = "ID item id")
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "Mã item code")
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "Tên item name")
    String itemName;

    // Tai khoan cua Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Schema(description = "ID item account id")
    String itemAccountId;

    @Schema(description = "ID site id")
    Long siteId;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    @Schema(description = "Mã site code")
    String siteCode;

    @Schema(description = "Ten nha may/chi nhanh, bo sung tu danh muc kho", accessMode = Schema.AccessMode.READ_ONLY)
    String siteName;

    @Schema(description = "ID warehouse id")
    Long warehouseId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    @Schema(description = "ID warehouse code")
    String warehouseCode;

    @Schema(description = "Ten kho, bo sung tu danh muc kho", accessMode = Schema.AccessMode.READ_ONLY)
    String warehouseName;

    // Don vi phong ban
    @Schema(description = "ID org id")
    Long orgId;

    // Don vi tinh
    @Schema(description = "Thông tin unit")
    String unit;

    // Vi tri trong kho (Ke...)
    @Schema(description = "ID location")
    String location;

    // So luong
    @Schema(description = "Số lượng quantity")
    BigDecimal quantity;

    // Don gia
    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    @Schema(description = "ID total amount")
    BigDecimal totalAmount;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    @Schema(description = "Thông tin key")
    String key;

}
