package com.xdp.scm_po.sdk.dto.projection;

import java.math.BigDecimal;

public interface PoGrInvUsageProjection {

    String getToleranceType();

    BigDecimal getToleranceRate();

    String getPoHeaderCode();
    Long getPoTransactionId();

    Long getPoItemId();
    Long getPoSiteId();
    Long getPoWarehouseId();
    String getPoUnit();
    Double getPoQuantity();
    Double getPoMaxAllowedQuantity();
    Double getPoRemainingQuantity();

    Double getGrQuantity();
    String getGrUnit();

    Double getInvQuantity();
    String getInvUnit();

}