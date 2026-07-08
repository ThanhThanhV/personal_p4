package com.xdp.po.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class InventoryReceiptReportRowDTO {
    Instant transactionDate;
    Instant documentDate;
    String receiptCode;
    Integer status;
    String transCode;
    String currency;
    BigDecimal exchangeRate;
    String vendorCode;
    String poCode;
    String referencePrCode;
    String itemCode;
    String itemName;
    String warehouseCode;
    String unit;
    BigDecimal purchaseQuantity;
    BigDecimal purchaseUnitPrice;
    BigDecimal purchaseTotalAmount;
    BigDecimal discountPercent;
    BigDecimal discount;
    BigDecimal finalUnitCost;
    BigDecimal taxAmount;
    BigDecimal totalAmountAfterTax;
    String receiver;
}

