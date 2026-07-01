package com.xdp.scm_po.sdk.dto.projection;

import java.math.BigDecimal;

public interface PoGrInvUsageProjection {

    String getToleranceType();

    BigDecimal getToleranceRate();

    String getPoHeaderCode();
    Long getPoTransactionId();

    String getPoItemCode();
    String getPoSiteCode();
    String getPoWarehouseCode();
    String getPoUnit();
    BigDecimal getPoQuantity();
    BigDecimal getPoMaxAllowedQuantity();
    BigDecimal getPoRemainingQuantity();

    BigDecimal getGrQuantity();
    String getGrUnit();

    BigDecimal getInvQuantity();
    String getInvUnit();

}