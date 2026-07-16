package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Thông tin nguồn cung PO còn mở")
public class PoOpenSupplyDTO {

    @Schema(description = "ID transaction id")
    Long transactionId;

    @Schema(description = "Mã po header code")
    String poHeaderCode;

    @Schema(description = "ID item id")
    Long itemId;

    @Schema(description = "ID item code")
    String itemCode;

    @Schema(description = "ID site id")
    Long siteId;

    @Schema(description = "Mã site code")
    String siteCode;

    @Schema(description = "ID warehouse id")
    Long warehouseId;

    @Schema(description = "ID warehouse code")
    String warehouseCode;

    @Schema(description = "Thông tin unit")
    String unit;

    @Schema(description = "Ngày hoặc thời điểm promise date")
    Instant promiseDate;

    // Tong so luong dat tren dong PO
    @Schema(description = "Số lượng quantity")
    BigDecimal quantity;

    // So luong con lai chua nhan = quantity - so luong da nhan qua GR (RefUsage PO->GR, status active)
    @Schema(description = "ID remaining qty")
    BigDecimal remainingQty;

}
