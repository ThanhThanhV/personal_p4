package com.xdp.po.dto.projection;

public interface RemainingInfo {

    /* Info Remaining */
    Double getTotalQuantity();
    Double getDraftQuantity();
    Double getUsedQuantity();
    Double getOtherDraftQuantity();
    Double getOtherUsedQuantity();
    Double getRemainingQuantity();
    Double getMaxAllowedQuantity();

}
