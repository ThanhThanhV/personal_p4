package com.xdp.po.utils;

import java.util.Set;

/**
 * Điều kiện áp dụng khống chế PO vs PR:
 * - PERCENT: chỉ check % giá trị PO vượt PR.
 * - AMOUNT: chỉ check mức chênh lệch tuyệt đối (VNĐ) / item.
 * - BOTH: check đồng thời cả 2 điều kiện (AND).
 */
public class PoPrToleranceCheckType {

    public static final String PERCENT = "PERCENT";
    public static final String AMOUNT = "AMOUNT";
    public static final String BOTH = "BOTH";

    public static final Set<String> ALL = Set.of(PERCENT, AMOUNT, BOTH);

    private PoPrToleranceCheckType() {
    }
}
