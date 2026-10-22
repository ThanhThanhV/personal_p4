package com.xdp.po.report.common;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BusinessState;
import com.xdp.po.report.common.dto.BaseDateReportRequest;
import com.xdp.po.report.common.dto.BaseItemReportRequest;
import com.xdp.po.utils.ApplicationConstants.Report;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Chuẩn hóa bộ lọc tại PO; không sửa request gốc và không thực hiện I/O.
 */
public final class ReportFilters {

    private ReportFilters() {
    }

    /**
     * Từ khóa bộ chọn: trim; null/rỗng/# đều biểu diễn không giới hạn tìm kiếm.
     */
    public static String keyword(String value) {
        String normalized = value == null ? "" : value.trim();
        return Report.ALL_CODES.equals(normalized) ? "" : normalized;
    }

    /**
     * Luôn xác thực tenant và khoảng ngày trước khi đọc DB hoặc gọi service nguồn.
     */
    public static void validatePeriod(
            RequestContext context,
            BaseDateReportRequest request,
            BusinessState error
    ) {
        if (context == null
                || context.getCompanyId() == null
                || context.getCompanyId() <= 0
                || request == null
                || request.getFromDate() == null
                || request.getToDate() == null
                || request.getFromDate().isAfter(request.getToDate())) {
            throw new BusinessException(error);
        }
    }

    /**
     * Sao chép/chuẩn hóa phần chung; caller bổ sung filter đặc thù như PO và loại giao dịch.
     */
    public static void copyItemFilters(BaseItemReportRequest source, BaseItemReportRequest target) {
        target.setFromDate(source.getFromDate());
        target.setToDate(source.getToDate());
        target.setItemIds(ids(source.getItemIds()));
        target.setItemCodes(codes(source.getItemCodes()));
        target.setItemKeyword(source.getItemKeyword() == null ? "" : source.getItemKeyword().trim());
    }

    /**
     * Dấu # biểu diễn không giới hạn; loại bỏ cùng mã rỗng trước khi chuyển thành bộ lọc chính xác.
     */
    public static List<String> codes(List<String> values) {
        if (values == null) {
            return List.of();
        }

        return values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isEmpty() && !Report.ALL_CODES.equals(value))
                .distinct()
                .toList();
    }

    /**
     * ID danh mục phải dương; bỏ null và trùng, không bỏ ID sai vì sẽ làm rộng bộ lọc ngoài ý muốn.
     */
    public static List<Long> ids(List<Long> values) {
        if (values == null) {
            return List.of();
        }

        List<Long> result = values.stream().filter(Objects::nonNull).distinct().toList();
        if (result.stream().anyMatch(id -> id <= 0)) {
            throw new BusinessException(ValidationCode.request_invalid);
        }

        return result;
    }

    /**
     * Chỉ dùng cho mã nghiệp vụ không phân biệt hoa thường; không đổi hoa/thường của mã hàng/PO.
     */
    public static List<String> uppercaseCodes(List<String> values) {
        return codes(values).stream()
                .map(value -> value.toUpperCase(Locale.ROOT))
                .distinct()
                .toList();
    }
}
