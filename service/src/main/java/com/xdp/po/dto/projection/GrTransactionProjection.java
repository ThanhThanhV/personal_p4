package com.xdp.po.dto.projection;

public interface GrTransactionProjection extends BaseTransactionInfo, BaseInfo, RefInfo, RemainingInfo {

    Double getUsedQtyAtTime();

    Double getRemainQtyAtTime();

}
