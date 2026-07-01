package com.xdp.po.dto.response.report;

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
public class ExecutePurchaseReportResponse {

    Instant orderDate;                   // Ngày đặt hàng

    String purchaseCode;              // Mã mua hàng

    String purchaseOrderType;         // Loại đơn mua hàng

    String supplierName;              // Tên nhà cung cấp

    String currency;                  // Loại tiền tệ (mã tiền tệ)

    BigDecimal exchangeRate;          // Tỷ giá

    String itemCode;                  // Mã hàng hóa vật tư (HHVT)

    String itemName;                  // Tên hàng hóa vật tư

    String warehouseName;             // Kho

    String unitOfMeasure;             // Đơn vị tính

    BigDecimal requestedQuantity;     // Số lượng yêu cầu mua

    BigDecimal receivedQuantity;      // Số lượng đã nhập kho

    BigDecimal remainingQuantity;     // Số lượng còn phải nhập

    String referenceGrCode;           // Mã GR tham chiếu (Goods Receipt)

    String status;                    // Trạng thái

}
