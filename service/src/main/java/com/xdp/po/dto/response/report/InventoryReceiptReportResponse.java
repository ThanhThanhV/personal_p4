package com.xdp.po.dto.response.report;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class InventoryReceiptReportResponse {

    Instant transactionDate;          // Ngày giao dịch

    private String receiptCode;            // Mã phiếu nhập

    private String supplierName;           // Tên nhà cung cấp

    private String currency;               // Loại tiền tệ

    private BigDecimal exchangeRate;       // Tỷ giá

    private String itemCode;               // Mã hàng hóa vật tư (HHVT)

    private String itemName;               // Tên hàng hóa vật tư

    private String warehouseName;          // Tên kho

    private String unitOfMeasure;          // Đơn vị tính

    private BigDecimal purchaseUnitPrice;  // Đơn giá nhập

    private BigDecimal purchaseQuantity;   // Số lượng nhập

    private BigDecimal purchaseTotalAmount;// Tổng tiền nhập

    private BigDecimal returnUnitPrice;    // Đơn giá trả nhà cung cấp

    private BigDecimal returnQuantity;     // Số lượng trả nhà cung cấp

    private BigDecimal returnTotalAmount;  // Tổng tiền trả nhà cung cấp

    private BigDecimal quantityDifference; // Số lượng chênh lệch (nhập - trả)

    private BigDecimal amountDifference;   // Tổng tiền chênh lệch (nhập - trả)

    private String returnOrderCode;        // Mã phiếu trả NCC (có thể có nhiều phiếu)

    private String status;                 // Trạng thái chứng từ

    private String transactionType;        // Loại giao dịch (nhập, trả...)

    private String referencePoCode;        // Mã PO tham chiếu (PO header)

    String standardUnitOfMeasure;          // ĐVT Tiêu chuẩn(cơ sở)

    BigDecimal convertedPurchaseQuantity;   // Số lượng nhập quy đổi (DVT tiêu chuẩn)

    BigDecimal convertedPurchaseUnitPrice;  // Đơn giá nhập quy đổi (DVT tiêu chuẩn)

    Instant documentDate;                  // Ngày nhập kho (bổ sung)

}
