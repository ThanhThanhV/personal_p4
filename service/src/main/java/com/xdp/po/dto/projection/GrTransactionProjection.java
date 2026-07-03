package com.xdp.po.dto.projection;

import java.math.BigDecimal;

public interface GrTransactionProjection extends BaseTransactionInfo, BaseInfo, RefInfo, RemainingInfo {

    BigDecimal getUsedQtyAtTime();

    BigDecimal getRemainQtyAtTime();

}
