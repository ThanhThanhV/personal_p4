package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.time.Instant;

public interface PoTransactionProjection extends BaseTransactionInfo, BaseInfo, RefInfo, RemainingInfo {

    Instant getPromiseDate();

    String getTaxType();

    Double getTaxRate();

    BigDecimal getTaxAmount();

    BigDecimal getTotalAmountAfterTax();

    Double getUsedQtyAtTime();

    Double getRemainQtyAtTime();

}
