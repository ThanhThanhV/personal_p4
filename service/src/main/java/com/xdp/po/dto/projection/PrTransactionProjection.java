package com.xdp.po.dto.projection;

import java.util.Date;

public interface PrTransactionProjection extends BaseTransactionInfo, RemainingInfo {

    Date getPromiseDate();

}
