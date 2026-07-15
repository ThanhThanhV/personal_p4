package com.xdp.po.dto.response.report;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Kết quả báo cáo thực hiện mua hàng")
public class ExecutePurchaseReportResponse {

    @Schema(description = "Ngày hoặc thời điểm order date")
    Instant orderDate;                   // Ngày đặt hàng

    @Schema(description = "Mã purchase code")
    String purchaseCode;              // Mã mua hàng

    @Schema(description = "Thông tin purchase order type")
    String purchaseOrderType;         // Loại đơn mua hàng

    @Schema(description = "ID supplier name")
    String supplierName;              // Tên nhà cung cấp

    @Schema(description = "Thông tin currency")
    String currency;                  // Loại tiền tệ (mã tiền tệ)

    @Schema(description = "Tỷ lệ exchange rate")
    BigDecimal exchangeRate;          // Tỷ giá

    @Schema(description = "Mã item code")
    String itemCode;                  // Mã hàng hóa vật tư (HHVT)

    @Schema(description = "ID item name")
    String itemName;                  // Tên hàng hóa vật tư

    @Schema(description = "Tên warehouse name")
    String warehouseName;             // Kho

    @Schema(description = "Thông tin unit of measure")
    String unitOfMeasure;             // Đơn vị tính

    @Schema(description = "Số lượng requested quantity")
    BigDecimal requestedQuantity;     // Số lượng yêu cầu mua

    @Schema(description = "ID received quantity")
    BigDecimal receivedQuantity;      // Số lượng đã nhập kho

    @Schema(description = "Số lượng remaining quantity")
    BigDecimal remainingQuantity;     // Số lượng còn phải nhập

    @Schema(description = "Mã reference gr code")
    String referenceGrCode;           // Mã GR tham chiếu (Goods Receipt)

    @Schema(description = "Trạng thái status")
    String status;                    // Trạng thái

}
