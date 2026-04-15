package com.xdp.po.dto.projection;

public interface ItemPriceProjection {

    Long getSiteId();

    Long getWarehouseId();

    Long getItemId();

    String getPurchaseType();

    String getPurchaseName();

    String getPurchaseTypeCode();

    String getPurchaseTypeName();

    Double getUnitCost();

    Boolean getLocked();

    String getSource();

    String getSupplier();

}