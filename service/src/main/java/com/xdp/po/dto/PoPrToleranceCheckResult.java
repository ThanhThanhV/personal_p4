package com.xdp.po.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PoPrToleranceCheckResult {

    boolean violated;

    // Tong gia tri PO da/dang keo tu dong PR nay (gom ca cac PO khac + dong dang nhap)
    BigDecimal poCumulativeAmount;

    // Gia tri dong PR goc
    BigDecimal prAmount;

    // Chenh lech = poCumulativeAmount - prAmount
    BigDecimal diffAmount;

    // Nguong cho phep theo %: prAmount * tolerancePercent / 100
    BigDecimal allowedByPercent;

    // Nguong cho phep tuyet doi (lay tu config)
    BigDecimal toleranceAmount;

    String checkType;
}
