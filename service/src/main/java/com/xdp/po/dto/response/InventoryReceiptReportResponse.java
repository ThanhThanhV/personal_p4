package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class InventoryReceiptReportResponse {
    @Schema(description = "ID transaction date")
    private Instant transactionDate;          // Ngày giao dịch

    @Schema(description = "Mã receipt code")
    private String receiptCode;            // Mã phiếu nhập

    @Schema(description = "Tên supplier name")
    @Schema(description = "Mã nhà cung cấp")
    private String supplierCode;           // Mã nhà cung cấp

    private String supplierName;           // Tên nhà cung cấp

    @Schema(description = "Thông tin currency")
    private String currency;               // Loại tiền tệ

    @Schema(description = "ID exchange rate")
    private BigDecimal exchangeRate;       // Tỷ giá

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    private String itemCode;               // Mã hàng hóa vật tư (HHVT)

    @Schema(description = "Tên mặt hàng/vật tư")
    private String itemName;               // Tên hàng hóa vật tư

    @Schema(description = "Tên kho hàng")
    private String warehouseName;          // Tên kho

    private String unitOfMeasure;          // Đơn vị tính

    private BigDecimal purchaseUnitPrice;  // Đơn giá nhập

    private BigDecimal purchaseQuantity;   // Số lượng nhập

    private BigDecimal discountPercent;    // Chiết khấu %

    private BigDecimal discountAmount;     // Số tiền chiết khấu

    private BigDecimal finalUnitPrice;     // Đơn giá sau cùng (sau chiết khấu)

    private BigDecimal amountBeforeTax;    // Thành tiền trước thuế

    private BigDecimal vatAmount;          // Thuế GTGT

    private BigDecimal amountAfterTax;     // Thành tiền sau thuế

    private String receiver;               // Người nhận hàng (nếu có)

    private String status;                 // Trạng thái chứng từ

    private String transactionType;        // Loại giao dịch (nhập, trả...)

    private String referencePoCode;        // Mã PO tham chiếu (PO header)

    private String referencePrCode;        // Mã PR tham chiếu (PO transaction refHeaderCode)

    private String standardUnitOfMeasure;          // ĐVT Tiêu chuẩn(cơ sở)

    private BigDecimal convertedPurchaseQuantity;   // Số lượng nhập quy đổi (DVT tiêu chuẩn)

    private BigDecimal convertedPurchaseUnitPrice;  // Đơn giá nhập quy đổi (DVT tiêu chuẩn)

    private Instant documentDate;                     // Ngày nhập kho (bổ sung)

    private String transaction;              // Loại nhập kho (GR / GI)

    private String siteName;               // Tên nhà máy/xưởng
}
