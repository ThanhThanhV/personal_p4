package com.xdp.scm_po.sdk.dto;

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
public class GrTransactionDTO {

    Long id;

    String type;

    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    Long headerId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    String headerCode;

    // Ma yeu cau mua hang
    String prHeaderCode;

    // ID tham chieu Giao dich
    Long refId;

    // Ma tham chieu Giao dich
    String refCode;

    // Ma tham chieu cua Phieu
    String refHeaderCode;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Tai khoan cua Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemAccountId;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    // Don vi phong ban
    Long orgId;

    // Don vi tinh
    String unit;

    // Vi tri trong kho (Ke...)
    String location;

    // So luong
    Double quantity;

    // Don gia
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    String description;

    String key;

}
