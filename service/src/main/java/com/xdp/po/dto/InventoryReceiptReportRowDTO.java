package com.xdp.po.dto;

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
@Schema(description = "Dòng dữ liệu báo cáo nhập kho")
public class InventoryReceiptReportRowDTO {
    @Schema(description = "Ngày hoặc thời điểm transaction date")
    Instant transactionDate;

    @Schema(description = "Ngày hoặc thời điểm document date")
    Instant documentDate;

    @Schema(description = "Mã receipt code")
    String receiptCode;

    @Schema(description = "Trạng thái status")
    Integer status;

    @Schema(description = "Mã trans code")
    String transCode;

    @Schema(description = "Thông tin currency")
    String currency;

    @Schema(description = "Tỷ lệ exchange rate")
    BigDecimal exchangeRate;

    @Schema(description = "ID vendor code")
    String vendorCode;

    @Schema(description = "Mã po code")
    String poCode;

    @Schema(description = "Mã reference pr code")
    String referencePrCode;

    @Schema(description = "ID item id")
    Long itemId;

    @Schema(description = "Mã item code")
    String itemCode;

    @Schema(description = "Tên item name")
    String itemName;

    @Schema(description = "ID warehouse id")
    Long warehouseId;

    @Schema(description = "Mã warehouse code")
    String warehouseCode;

    @Schema(description = "ID unit")
    String unit;

    @Schema(description = "Số lượng purchase quantity")
    BigDecimal purchaseQuantity;

    @Schema(description = "Giá trị tiền purchase unit price")
    BigDecimal purchaseUnitPrice;

    @Schema(description = "Giá trị tiền purchase total amount")
    BigDecimal purchaseTotalAmount;

    @Schema(description = "Tỷ lệ discount percent")
    BigDecimal discountPercent;

    @Schema(description = "Thông tin discount")
    BigDecimal discount;

    @Schema(description = "Giá trị tiền final unit cost")
    BigDecimal finalUnitCost;

    @Schema(description = "Giá trị tiền tax amount")
    BigDecimal taxAmount;

    @Schema(description = "ID total amount after tax")
    BigDecimal totalAmountAfterTax;

    @Schema(description = "Thông tin receiver")
    String receiver;

    @Schema(description = "Loại nhập kho (GR / GI)")
    String transaction;

    @Schema(description = "ID nhà máy/xưởng")
    Long siteId;
}

