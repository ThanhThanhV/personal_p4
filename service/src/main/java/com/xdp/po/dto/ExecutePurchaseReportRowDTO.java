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
public class ExecutePurchaseReportRowDTO {
    Instant orderDate;
    String poCode;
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
    String grHeaderCode;
    BigDecimal grQuantity;
}
