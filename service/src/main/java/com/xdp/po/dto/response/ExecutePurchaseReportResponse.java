package com.xdp.po.dto.response;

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
    private Instant orderDate;                   // Ngày đặt hàng

    private String purchaseCode;              // Mã mua hàng

    private String purchaseOrderType;         // Loại đơn mua hàng

    private String supplierName;              // Tên nhà cung cấp

    private String currency;                  // Loại tiền tệ (mã tiền tệ)

    private BigDecimal exchangeRate;          // Tỷ giá

    private String itemCode;                  // Mã hàng hóa vật tư (HHVT)

    private String itemName;                  // Tên hàng hóa vật tư

    private String warehouseName;             // Kho

    private String unitOfMeasure;             // Đơn vị tính

    private BigDecimal requestedQuantity;     // Số lượng yêu cầu mua

    private BigDecimal receivedQuantity;      // Số lượng đã nhập kho

    private BigDecimal remainingQuantity;     // Số lượng còn phải nhập

    private String referenceGrCode;           // Mã GR tham chiếu (Goods Receipt)

    private String status;                    // Trạng thái
}
