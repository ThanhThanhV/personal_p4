package com.xdp.po.dto.external;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * TASK-007946 — dòng SO trả về từ so-service-v3 (POST /so-transaction/search-for-po), dùng cho
 * field "Đơn bán hàng" ở popup PO. Khớp field PHẲNG của SoTransactionRefPOResponse bên
 * so-service-v3 (KHÁC cấu trúc lồng remainingInfo của scm-so-sdk cũ — không còn dùng nữa).
 */
@Data
@NoArgsConstructor
public class SoTransactionRefPODTO {
    private Long id;
    private String code;
    private Long headerId;
    private String headerCode;
    private Long itemId;
    private String itemCode;
    private String itemName;
    private String unit;
    private BigDecimal quantity;
    private BigDecimal remainingQuantity;
}
