package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ExecutePurchaseReportResponse {
    @Schema(description = "ID order date")
    private Instant orderDate;                   // Ngày đặt hàng

    @Schema(description = "Mã purchase code")
    private String purchaseCode;              // Mã mua hàng

    @Schema(description = "Thông tin purchase order type")
    private String purchaseOrderType;         // Loại đơn mua hàng

    @Schema(description = "Tên supplier name")
    private String supplierName;              // Tên nhà cung cấp

    private String currency;                  // Loại tiền tệ (mã tiền tệ)

    private BigDecimal exchangeRate;          // Tỷ giá

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    private String itemCode;                  // Mã hàng hóa vật tư (HHVT)

    @Schema(description = "Tên mặt hàng/vật tư")
    private String itemName;                  // Tên hàng hóa vật tư

    @Schema(description = "Tên kho hàng")
    private String warehouseName;             // Kho

    private String unitOfMeasure;             // Đơn vị tính

    private BigDecimal requestedQuantity;     // Số lượng yêu cầu mua

    private BigDecimal receivedQuantity;      // Số lượng đã nhập kho

    private BigDecimal remainingQuantity;     // Số lượng còn phải nhập

    private String referenceGrCode;           // Mã GR tham chiếu (Goods Receipt)

    private String status;                    // Trạng thái
}
