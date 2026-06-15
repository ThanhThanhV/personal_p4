package com.xdp.po.dto.projection;

import com.xdp.po.utils.MapUtils;

import java.math.BigDecimal;
import java.util.Map;

public interface BaseTransactionInfo {

    Long getId();

    String getCode();

    Long getHeaderId();

    String getHeaderCode();

    /* Info Item */
    Long getItemId();

    String getItemCode();

    String getItemName();

    Long getSiteId();

    Long getWarehouseId();

    Long getOrgId();

    String getOrgCode();

    String getUnit();

    String getLocation();

    Double getQuantity();

    BigDecimal getUnitCost();

    String getTaxType();

    Double getTaxRate();

    BigDecimal getTaxAmount();

    BigDecimal getTotalAmountAfterTax();

    BigDecimal getTotalAmount();

    String getDescription();

    String getData();

    default Map<String, Object> getDataMap() {
        return MapUtils.convertStringToMap(getData());
    }

}

