package com.xdp.po.utils;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BusinessState;
import com.xdp.lib.utils.MessageContext;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import org.apache.commons.lang3.ObjectUtils;

import java.util.*;
import java.util.regex.Pattern;

public class ValidateUtils {

    // Regex: chi cho phep chu, so va gach duoi cho ma nhap moi
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Za-z0-9_]+$");

    public static void validateStatus(Integer status) {
        Set<Integer> allowed = Set.of(
                ApplicationConstants.STATUS_NEW,
                ApplicationConstants.STATUS_RE_OPEN,
                // TASK-008789 — đơn đã duyệt được mở ra sửa thì phải LƯU và GỬI DUYỆT LẠI được,
                // nếu không thì vào được trạng thái mà không làm gì được, đúng thứ nó sinh ra để làm.
                ApplicationConstants.STATUS_ADJUSTING
        );

        if (!allowed.contains(status)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }
    }

    public static void validateStatusCancel(Integer status) {
        Set<Integer> allowed = Set.of(
                ApplicationConstants.STATUS_REJECTED,
                ApplicationConstants.STATUS_CANCELLED
        );

        if (!allowed.contains(status)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }
    }

    public static void validateStatusClose(String type, String closeStatus, Integer status) {
        // Neu da CLOSE ---> Khong cho phep CLOSE
        if (ApplicationConstants.BusinessStatus.CLOSE.getValue().equals(closeStatus)) {
            String pr = ApplicationConstants.BusinessType.PR.getValue();
            String po = ApplicationConstants.BusinessType.PO.getValue();
            String gr = ApplicationConstants.BusinessType.GR.getValue();

            String upperType = type.toUpperCase();

            if (upperType.equals(pr)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_exists_close);
            }
            if (upperType.equals(po)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.po_header_exists_close);
            }
            if (upperType.equals(gr)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.gr_header_exists_close);
            }
        }

        // Chi cho phep CLOSE khi dang APPROVED
        if (!ApplicationConstants.STATUS_APPROVED.equals(status)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }
    }


    public static void validateInput(Long rootId) {
        if (rootId == 0L || ObjectUtils.isEmpty(rootId)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }
    }

    /*public static void validateAndUpdateQuantity(
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id,
            String refCode,
            double quantity,
            double oldQuantity,
            double checkQuantity, // So luong quy doi de check
            Map<String, Double> quantityUsedByMap,
            Map<String, Double> updateQuantityByMap,
            ApplicationConstants.ValidationCode validationCode
    ) {
        // Tong so luong da dung o cac chung tu khac
        double totalUsedInOthers = quantityUsedByMap.getOrDefault(refCode, 0.0);

        // So luong moi = (Thay doi hien tai) + (Da dung o chuc tu khac)
        // double newQuantity = totalUsedInOthers + Math.max(quantity, oldQuantity);
        double newQuantity = totalUsedInOthers - oldQuantity + quantity;

        // Kiem tra co vuot so luong cho phep khong
        if (checkQuantity - newQuantity < 0) {
            if (ObjectUtils.isNotEmpty(validationCode)) {
                handleInfoMessages(showError, infoMessages, id, "quantity", validationCode);
            }
        } else {
            updateQuantityByMap.put(refCode, newQuantity);
        }
    }*/

    public static <K, V> void checkExists(Map<K, V> map, K key, BusinessState error) {
        if (ObjectUtils.isNotEmpty(key) && !map.containsKey(key)) {
            throw new BusinessException(error);
        }
    }

    public static void handleInfoMessages(
            boolean showError,
            Map<Long, List<InfoMessageDTO>> infoMessages,
            Long id,
            String field,
            ApplicationConstants.ValidationCode validationCode,
            Object... args
    ) {
        if (showError) {
            InfoMessageDTO infoMessageDTO = InfoMessageDTO.builder()
                    .field(field)
                    .message(MessageContext.getMessage(validationCode.getMsg(), args))
                    .build();

            // computeIfAbsent de thread-safe khi tao list
            infoMessages.computeIfAbsent(id, k -> Collections.synchronizedList(new ArrayList<>()))
                    .add(infoMessageDTO);

        } else {
            String errorMessage = MessageContext.getMessage(validationCode.getMsg(), args);
            throw new BusinessException(validationCode.getCode(), errorMessage);
        }
    }

    /**
     * Kiểm tra mã (code) có hợp lệ không.
     *
     * @param code mã cần kiểm tra
     * @return true nếu hợp lệ (chỉ chứa A-Z, a-z, 0-9, _)
     */
    public static boolean isValidCode(String code) {
        if (ObjectUtils.isEmpty(code)) {
            return false;
        }
        return CODE_PATTERN.matcher(code).matches();
    }

    /**
     * Ngoại lệ chỉ đến từ mã đã đọc trong DB, không tin ID do client gửi.
     */
    public static void validateCode(String code, String existingCode) {
        if (code != null && !code.isBlank() && Objects.equals(code, existingCode)
                && code.codePoints().noneMatch(Character::isISOControl)) {
            return;
        }
        validateCode(code);
    }

    public static void validateCode(String code) {
        if (!isValidCode(code)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.format_field_code);
        }
    }

}
