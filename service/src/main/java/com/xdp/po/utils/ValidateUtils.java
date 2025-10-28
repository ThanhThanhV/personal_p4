package com.xdp.po.utils;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BusinessState;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Map;
import java.util.regex.Pattern;

public class ValidateUtils {

    // Regex: chi cho phep chu, so, gach duoi va gach ngang
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_-]+$");

    public static <K, V> void checkExists(Map<K, V> map, K key, BusinessState error) {
        if (ObjectUtils.isNotEmpty(key) && !map.containsKey(key)) {
            throw new BusinessException(error);
        }
    }

    /**
     * Kiểm tra mã (code) có hợp lệ không.
     *
     * @param code mã cần kiểm tra
     * @return true nếu hợp lệ (chỉ chứa A-Z, a-z, 0-9, _, -)
     */
    public static boolean isValidCode(String code) {
        if (ObjectUtils.isEmpty(code)) {
            return false;
        }
        return CODE_PATTERN.matcher(code).matches();
    }

    public static void validateCode(String code) {
        if (!isValidCode(code)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.format_field_code);
        }
    }

}
