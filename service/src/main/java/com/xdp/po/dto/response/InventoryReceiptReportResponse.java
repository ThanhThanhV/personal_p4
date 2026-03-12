package com.xdp.po.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class InventoryReceiptReportResponse {
    private Date transactionDate;          // Ngày giao dịch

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
}
