package com.xdp.po.utils;

import org.apache.commons.lang3.StringUtils;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

/**
 * Utility class xử lý định dạng và parse ngày tháng cho scm-po-service.
 */
public class DateUtils {

    public static final String PATTERN_DATE_TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";
    public static final String PATTERN_DATE_TIME_FORMAT_DMY = "dd/MM/yyyy HH:mm:ss";
    public static final String PATTERN_DATE_FORMAT_DMY = "dd/MM/yyyy";
    public static final ZoneId DEFAULT_ZONE_ID = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter
            .ofPattern(PATTERN_DATE_TIME_FORMAT_DMY)
            .withZone(DEFAULT_ZONE_ID);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern(PATTERN_DATE_FORMAT_DMY)
            .withZone(DEFAULT_ZONE_ID);

    private DateUtils() {
    }

    public static String parseDateTime(String dateStr) {
        return parseDateTime((Object) dateStr);
    }

    public static String parseDateTime(Object dateObj) {
        if (dateObj == null) {
            return null;
        }

        Instant instant = null;
        if (dateObj instanceof Number number) {
            instant = Instant.ofEpochMilli(number.longValue());
        } else if (dateObj instanceof Instant inst) {
            instant = inst;
        } else if (dateObj instanceof Date date) {
            instant = date.toInstant();
        } else if (dateObj instanceof String str && StringUtils.isNotBlank(str)) {
            String trimmed = str.trim();
            if (trimmed.matches("\\d+")) {
                try {
                    instant = Instant.ofEpochMilli(Long.parseLong(trimmed));
                } catch (Exception ignore) {}
            }
            if (instant == null) {
                try {
                    instant = Instant.parse(trimmed);
                } catch (Exception ignore) {}
            }
            if (instant == null) {
                try {
                    OffsetDateTime odt = OffsetDateTime.parse(trimmed);
                    instant = odt.toInstant();
                } catch (Exception ignore) {}
            }
            if (instant == null) {
                String clean = trimmed;
                if (clean.contains("T")) {
                    clean = clean.replace("T", " ");
                }
                if (clean.contains("+")) {
                    clean = clean.substring(0, clean.indexOf("+"));
                }
                if (clean.endsWith("Z") || clean.endsWith("z")) {
                    clean = clean.substring(0, clean.length() - 1);
                }
                if (clean.contains(".")) {
                    clean = clean.substring(0, clean.indexOf("."));
                }
                return clean.trim();
            }
        }

        if (instant != null) {
            return DATE_TIME_FORMATTER.format(instant);
        }
        return null;
    }

    /**
     * Format Instant sang chuỗi ngày theo pattern (mặc định dd/MM/yyyy).
     */
    public static String formatDate(Instant instant, String pattern) {
        if (instant == null) return null;
        if (StringUtils.isBlank(pattern) || PATTERN_DATE_FORMAT_DMY.equals(pattern)) {
            return DATE_FORMATTER.format(instant);
        }
        return DateTimeFormatter.ofPattern(pattern).withZone(DEFAULT_ZONE_ID).format(instant);
    }

    public static String formatDate(Instant instant) {
        return formatDate(instant, PATTERN_DATE_FORMAT_DMY);
    }

    public static Timestamp toTimestamp(Instant instant) {
        return instant != null ? Timestamp.from(instant) : null;
    }
}
