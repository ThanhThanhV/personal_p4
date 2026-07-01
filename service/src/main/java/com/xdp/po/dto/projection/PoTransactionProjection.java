package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.time.Instant;

public interface PoTransactionProjection extends BaseTransactionInfo, BaseInfo, RefInfo, RemainingInfo {

    Instant getPromiseDate();

    String getTaxType();

    BigDecimal getTaxRate();

    BigDecimal getTaxAmount();

    BigDecimal getTotalAmountAfterTax();

    BigDecimal getUsedQtyAtTime();

    BigDecimal getRemainQtyAtTime();

}
