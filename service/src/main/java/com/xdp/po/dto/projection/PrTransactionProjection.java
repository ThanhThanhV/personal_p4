package com.xdp.po.dto.projection;

import java.time.Instant;

public interface PrTransactionProjection extends BaseTransactionInfo, BaseInfo, RemainingInfo {

    Instant getPromiseDate();

}
