package com.xdp.po.dto.response.report;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class InventoryReceiptReportResponse {

    Instant transactionDate;          // Ngày giao dịch

     String receiptCode;            // Mã phiếu nhập

     String supplierName;           // Tên nhà cung cấp

     String currency;               // Loại tiền tệ

     BigDecimal exchangeRate;       // Tỷ giá

     String itemCode;               // Mã hàng hóa vật tư (HHVT)

     String itemName;               // Tên hàng hóa vật tư

     String warehouseName;          // Tên kho

     String unitOfMeasure;          // Đơn vị tính

     BigDecimal purchaseUnitPrice;  // Đơn giá nhập

     BigDecimal purchaseQuantity;   // Số lượng nhập

     BigDecimal purchaseTotalAmount;// Tổng tiền nhập

     BigDecimal returnUnitPrice;    // Đơn giá trả nhà cung cấp

     BigDecimal returnQuantity;     // Số lượng trả nhà cung cấp

     BigDecimal returnTotalAmount;  // Tổng tiền trả nhà cung cấp

     BigDecimal quantityDifference; // Số lượng chênh lệch (nhập - trả)

     BigDecimal amountDifference;   // Tổng tiền chênh lệch (nhập - trả)

     String returnOrderCode;        // Mã phiếu trả NCC (có thể có nhiều phiếu)

     String status;                 // Trạng thái chứng từ

     String transactionType;        // Loại giao dịch (nhập, trả...)

     String referencePoCode;        // Mã PO tham chiếu (PO header)

    String standardUnitOfMeasure;          // ĐVT Tiêu chuẩn(cơ sở)

    BigDecimal convertedPurchaseQuantity;   // Số lượng nhập quy đổi (DVT tiêu chuẩn)

    BigDecimal convertedPurchaseUnitPrice;  // Đơn giá nhập quy đổi (DVT tiêu chuẩn)

    Instant documentDate;                  // Ngày nhập kho (bổ sung)

}
