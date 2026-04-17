package com.xdp.po.dto.projection;

public interface ItemPriceProjection {

    Long getItemId();

    String getUnit();

    String getPurchaseType();

    String getPurchaseName();

    String getPurchaseTypeCode();

    String getPurchaseTypeName();

    Double getUnitCost();

    Boolean getLocked();

    String getSource();

    String getSourceType();

    String getSupplier();

}