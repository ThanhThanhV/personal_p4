package com.xdp.po.dto.projection;

import java.math.BigDecimal;
import java.util.Date;

public interface PoTransactionProjection extends BaseTransactionInfo, RefInfo, RemainingInfo {

    String getTaxType();
    Double getTaxRate();
    BigDecimal getTaxAmount();
    BigDecimal getTotalAmountAfterTax();

    Double getUsedQtyAtTime();
    Double getRemainQtyAtTime();

}
