package com.xdp.po.dto.projection;

import java.math.BigDecimal;

public interface RemainingInfo {

    /* Info Remaining */
    BigDecimal getTotalQuantity();

    BigDecimal getDraftQuantity();

    BigDecimal getUsedQuantity();

    BigDecimal getOtherDraftQuantity();

    BigDecimal getOtherUsedQuantity();

    BigDecimal getRemainingQuantity();

    BigDecimal getMaxAllowedQuantity();

}
