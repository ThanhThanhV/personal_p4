package com.xdp.po.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class HistoryOrderReportRowDTO {
    Instant orderDate;
    String orderCode;
    String typeCode;
    String supplierCode;
    String currency;
    BigDecimal exchangeRate;
    Integer status;
    String itemCode;
    String itemName;
    String warehouseCode;
    String unit;
    BigDecimal quantity;
    BigDecimal unitCost;
    BigDecimal totalAmount;
    BigDecimal taxRate;
    BigDecimal taxAmount;
    BigDecimal totalAmountAfterTax;
    BigDecimal discountPercent;
    BigDecimal discount;
    BigDecimal finalUnitCost;
    String refHeaderCode;
}
