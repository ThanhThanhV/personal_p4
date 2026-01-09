package com.xdp.po.utils;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;

public final class MoneyUtils {

    private static final DecimalFormatSymbols VN_SYMBOLS;
    private static final DecimalFormat MONEY_FORMAT;

    static {
        VN_SYMBOLS = new DecimalFormatSymbols();
        VN_SYMBOLS.setGroupingSeparator('.');
        VN_SYMBOLS.setDecimalSeparator(',');

        MONEY_FORMAT = new DecimalFormat("#,###.##", VN_SYMBOLS);
        MONEY_FORMAT.setGroupingSize(3);
        MONEY_FORMAT.setMaximumFractionDigits(2);
    }

    private MoneyUtils() {
    }

    /**
     * Nhan dinh dang Double / BigDecimal / Long / Integer
     */
    public static String format(Number value) {
        if (value == null) return "";

        BigDecimal data = toBigDecimal(value).stripTrailingZeros();
        return MONEY_FORMAT.format(data);
    }

    private static BigDecimal toBigDecimal(Number value) {
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Double || value instanceof Float) {
            return BigDecimal.valueOf(value.doubleValue());
        }
        if (value instanceof Long || value instanceof Integer) {
            return BigDecimal.valueOf(value.longValue());
        }
        return new BigDecimal(value.toString());
    }

}
