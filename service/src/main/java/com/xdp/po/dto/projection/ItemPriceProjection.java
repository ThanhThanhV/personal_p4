package com.xdp.po.dto.projection;

public interface ItemPriceProjection {

    String getPurchaseType();

    Long getItemId();

    Double getUnitCost();

    Boolean getLocked();

    String getSource();

    String getSupplier();

}