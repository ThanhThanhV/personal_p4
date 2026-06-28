package com.xdp.po.dto.projection;

import java.math.BigDecimal;

public interface ItemPriceProjection {

    String getItemCode();

    String getUnit();

    String getPurchaseType();

    String getPurchaseName();

    String getPurchaseTypeCode();

    String getPurchaseTypeName();

    BigDecimal getUnitCost();

    Boolean getLocked();

    String getSource();

    String getSourceType();

    String getSupplier();

}