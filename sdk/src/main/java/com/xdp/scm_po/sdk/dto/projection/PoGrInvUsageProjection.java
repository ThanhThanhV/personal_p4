package com.xdp.scm_po.sdk.dto.projection;

public interface PoGrInvUsageProjection {

    String getPoHeaderCode();
    Long getPoTransactionId();

    Long getPoItemId();
    Long getPoSiteId();
    Long getPoWarehouseId();
    String getPoUnit();
    Double getPoQuantity();

    Double getGrQuantity();
    String getGrUnit();

    Double getInvQuantity();
    String getInvUnit();

    // String getGrHeaderCode();
    // Long getGrTransactionId();

}