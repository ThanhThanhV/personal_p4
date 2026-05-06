package com.xdp.po.dto.projection;

import com.xdp.po.dto.RemainingInfoDTO;

import java.math.BigDecimal;

public interface PoTransactionRefProjection {

    Long getItemId();

    Long getSiteId();

    Long getWarehouseId();

    String getUnit();

    BigDecimal getUnitCost();

    BigDecimal getTotalAmount();

    BigDecimal getTotalAmountAfterTax();

    Double getTaxRate();

    Double getTotalQuantity();

    Double getDraftQuantity();

    Double getUsedQuantity();

    Double getMaxAllowedQuantity();

    default RemainingInfoDTO getRemainingInfo() {
        return new RemainingInfoDTO(
                getTotalQuantity(),
                getDraftQuantity(),
                getUsedQuantity(),
                getMaxAllowedQuantity()
        );
    }

}