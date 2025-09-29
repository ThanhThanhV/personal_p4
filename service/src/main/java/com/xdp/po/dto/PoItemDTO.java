package com.xdp.po.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Map;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong Chi tiet don dat hang
public class PoItemDTO extends XDPBaseDTO {

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    Long poHeaderId;

    // ID yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    Long prHeaderId;

    // ID chi tiet yeu cau mua hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.pr_item)
    Long prItemId;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    Long itemId;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    // Don vi tinh
    String unit;

    // So luong
    Double quantity;

    // Don gia
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    Map<String,Object> description;

}
