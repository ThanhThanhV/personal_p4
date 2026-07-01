package com.xdp.po.dto.projection;

import com.xdp.po.dto.RemainingInfoDTO;
import com.xdp.po.utils.MapUtils;

import java.math.BigDecimal;
import java.util.Map;

public interface PoTransactionRefProjection {

    Long getId();

    String getItemCode();

    String getSiteCode();

    String getWarehouseCode();

    String getUnit();

    BigDecimal getUnitCost();

    BigDecimal getTotalAmount();

    BigDecimal getTotalAmountAfterTax();

    String getToleranceType();

    BigDecimal getToleranceRate();

    BigDecimal getTaxRate();

    BigDecimal getTotalQuantity();

    BigDecimal getDraftQuantity();

    BigDecimal getUsedQuantity();

    BigDecimal getMaxAllowedQuantity();

    String getData();

    default Map<String, Object> getDataMap() {
        return MapUtils.convertStringToMap(getData());
    }

    default RemainingInfoDTO getRemainingInfo() {
        return new RemainingInfoDTO(
                getTotalQuantity(),
                getDraftQuantity(),
                getUsedQuantity(),
                getMaxAllowedQuantity()
        );
    }

}