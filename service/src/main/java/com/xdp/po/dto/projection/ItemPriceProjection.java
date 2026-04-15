package com.xdp.po.dto.projection;

public interface ItemPriceProjection {

    String getPurchaseType();

    String getPurchaseName();

    String getPurchaseTypeCode();

    String getPurchaseTypeName();

    Long getItemId();

    Double getUnitCost();

    Boolean getLocked();

    String getSource();

    String getSupplier();

}