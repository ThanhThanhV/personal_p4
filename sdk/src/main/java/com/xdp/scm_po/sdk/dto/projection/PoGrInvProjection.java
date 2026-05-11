package com.xdp.scm_po.sdk.dto.projection;

import java.time.Instant;

public interface PoGrInvProjection {
    // PO
    String getPoHeaderCode();
    Long getPoTransactionId();
    Long getPoItemId();
    Long getPoSiteId();
    Long getPoWarehouseId();
    String getPoUnit();
    Double getPoQuantity();

    // GR
    String getGrHeaderCode();
    Long getGrTransactionId();
    Double getGrQuantity();
    String getGrUnit();
    Double getGrBaseQuantity();
    String getGrBaseUnit();
    Instant getGrCreateDate();

    // INV_GR
    String getInvHeaderCode();
    Long getInvTransactionId();
    Double getInvQuantity();
    String getInvUnit();
    Double getInvBaseQuantity();
    String getInvBaseUnit();
    Instant getInvCreateDate();
}