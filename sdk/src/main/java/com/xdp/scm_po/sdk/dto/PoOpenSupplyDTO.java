package com.xdp.scm_po.sdk.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// 1 dong PO (po_transaction) dang mo cho 1 Item - PO da duyet (status=APPROVED), header chua dong
// (orderStatus != close) va con so luong chua nhan hang. Dung de cac service khac (vd MRP) gop
// Total Supply nguon PO theo item ma khong can biet truoc ma PO.
public class PoOpenSupplyDTO {

    Long transactionId;

    String poHeaderCode;

    String itemCode;

    String siteCode;

    String warehouseCode;

    String unit;

    Instant promiseDate;

    // Tong so luong dat tren dong PO
    BigDecimal quantity;

    // So luong con lai chua nhan = quantity - so luong da nhan qua GR (RefUsage PO->GR, status active)
    BigDecimal remainingQty;

}
