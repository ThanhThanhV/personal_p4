package com.xdp.scm_po.sdk.dto.projection;

import java.math.BigDecimal;
import java.time.Instant;

public interface PoGrInvProjection {
    // PO
    String getPoHeaderCode();
    Long getPoTransactionId();
    String getPoItemCode();
    String getPoSiteCode();
    String getPoWarehouseCode();
    String getPoUnit();
    BigDecimal getPoQuantity();

    // GR
    String getGrHeaderCode();
    Long getGrTransactionId();
    BigDecimal getGrQuantity();
    String getGrUnit();
    BigDecimal getGrBaseQuantity();
    String getGrBaseUnit();Instant getGrCreateDate();

    // INV_GR
    String getInvHeaderCode();
    Long getInvTransactionId();
    BigDecimal getInvQuantity();
    String getInvUnit();
    BigDecimal getInvBaseQuantity();
    String getInvBaseUnit();Instant getInvCreateDate();
}