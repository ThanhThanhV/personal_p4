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
// 1 dong PR (pr_transaction) con mo cho 1 Item - PR khac tu choi/huy/het han, chua dong (requestStatus != close),
// con SL chua dat PO. SL da dat = tong SL dong PO DA DUYET tham chieu dong PR (pot.refId) - cung dieu kien voi
// PoOpenSupplyDTO de 1 SL khong bi tinh 2 lan (PR + PO) hay roi mat (PO nhap chua tinh o PO nen van tinh o PR).
// Dung cho MRP gop nguon cung PR theo item.
@Schema(description = "Thông tin đề xuất mua (PR) còn mở")
public class PrOpenRequisitionDTO {
    @Schema(description = "ID dòng PR")
    Long transactionId;
    @Schema(description = "Mã PR")
    String prHeaderCode;
    @Schema(description = "ID hàng hóa")
    Long itemId;
    @Schema(description = "Mã hàng hóa")
    String itemCode;
    @Schema(description = "ID nhà máy")
    Long siteId;
    @Schema(description = "Mã nhà máy")
    String siteCode;
    @Schema(description = "ID kho")
    Long warehouseId;
    @Schema(description = "Mã kho")
    String warehouseCode;
    @Schema(description = "Đơn vị dòng PR")
    String unit;
    @Schema(description = "Ngày cần: ngày hứa giao của dòng, không có thì của PR, hạn PR, ngày yêu cầu")
    Instant requiredDate;
    @Schema(description = "SL dòng PR")
    BigDecimal quantity;
    @Schema(description = "SL đã đặt trên PO đã duyệt")
    BigDecimal orderedQty;
    @Schema(description = "SL còn chưa đặt PO = quantity − orderedQty")
    BigDecimal openQty;
}
