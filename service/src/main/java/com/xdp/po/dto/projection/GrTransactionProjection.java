package com.xdp.po.dto.projection;

public interface GrTransactionProjection extends BaseTransactionInfo, RefInfo, RemainingInfo {

    Double getUsedQtyAtTime();
    Double getRemainQtyAtTime();

}
