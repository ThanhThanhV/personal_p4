package com.xdp.po.dto.projection;

import com.xdp.po.dto.RemainingInfoDTO;

import java.math.BigDecimal;
import java.util.Map;

public interface PoTransactionRefProjection {

    Long getItemId();

    Long getSiteId();

    Long getWarehouseId();

    String getUnit();

    BigDecimal getUnitCost();

    BigDecimal getTotalAmount();

    BigDecimal getTotalAmountAfterTax();

    String getToleranceType();

    BigDecimal getToleranceRate();

    Double getTaxRate();

    Double getTotalQuantity();

    Double getDraftQuantity();

    Double getUsedQuantity();

    Double getMaxAllowedQuantity();

    Map<String, Object> getData();

    default RemainingInfoDTO getRemainingInfo() {
        return new RemainingInfoDTO(
                getTotalQuantity(),
                getDraftQuantity(),
                getUsedQuantity(),
                getMaxAllowedQuantity()
        );
    }

}