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
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Kết quả báo cáo nhập kho")
public class InventoryReceiptReportResponse {

    @Schema(description = "Ngày hoặc thời điểm transaction date")
    Instant transactionDate;          // Ngày giao dịch

     @Schema(description = "Mã receipt code")
     String receiptCode;            // Mã phiếu nhập

     @Schema(description = "Tên supplier name")
     @Schema(description = "Mã nhà cung cấp")
     String supplierCode;           // Mã nhà cung cấp

     String supplierName;           // Tên nhà cung cấp

     @Schema(description = "ID currency")
     String currency;               // Loại tiền tệ

     @Schema(description = "Tỷ lệ exchange rate")
     BigDecimal exchangeRate;       // Tỷ giá

     @Schema(description = "Mã item code")
     String itemCode;               // Mã hàng hóa vật tư (HHVT)

     @Schema(description = "Tên item name")
     String itemName;               // Tên hàng hóa vật tư

     @Schema(description = "ID warehouse name")
     String warehouseName;          // Tên kho

     @Schema(description = "Thông tin unit of measure")
     String unitOfMeasure;          // Đơn vị tính

     @Schema(description = "Giá trị tiền purchase unit price")
     BigDecimal purchaseUnitPrice;  // Đơn giá nhập

     @Schema(description = "Số lượng purchase quantity")
     BigDecimal purchaseQuantity;   // Số lượng nhập

     @Schema(description = "ID purchase total amount")
     BigDecimal purchaseTotalAmount;// Tổng tiền nhập

     @Schema(description = "Giá trị tiền return unit price")
     BigDecimal returnUnitPrice;    // Đơn giá trả nhà cung cấp

     @Schema(description = "Số lượng return quantity")
     BigDecimal returnQuantity;     // Số lượng trả nhà cung cấp

     @Schema(description = "Giá trị tiền return total amount")
     BigDecimal returnTotalAmount;  // Tổng tiền trả nhà cung cấp

     @Schema(description = "ID quantity difference")
     BigDecimal quantityDifference; // Số lượng chênh lệch (nhập - trả)

     @Schema(description = "Giá trị tiền amount difference")
     BigDecimal amountDifference;   // Tổng tiền chênh lệch (nhập - trả)

     @Schema(description = "Mã return order code")
     String returnOrderCode;        // Mã phiếu trả NCC (có thể có nhiều phiếu)

     @Schema(description = "Trạng thái status")
     String status;                 // Trạng thái chứng từ

     @Schema(description = "ID transaction type")
     String transactionType;        // Loại giao dịch (nhập, trả...)

     @Schema(description = "Mã reference po code")
     String referencePoCode;        // Mã PO tham chiếu (PO header)

    @Schema(description = "Thông tin standard unit of measure")
    String standardUnitOfMeasure;          // ĐVT Tiêu chuẩn(cơ sở)

    @Schema(description = "Số lượng converted purchase quantity")
    BigDecimal convertedPurchaseQuantity;   // Số lượng nhập quy đổi (DVT tiêu chuẩn)

    @Schema(description = "ID converted purchase unit price")
    BigDecimal convertedPurchaseUnitPrice;  // Đơn giá nhập quy đổi (DVT tiêu chuẩn)

    @Schema(description = "Ngày hoặc thời điểm document date")
    Instant documentDate;                  // Ngày nhập kho (bổ sung)

}
