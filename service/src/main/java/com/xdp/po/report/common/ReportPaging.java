package com.xdp.po.report.common;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BusinessState;
import com.xdp.po.utils.ApplicationConstants.Report;

import java.util.List;

/**
 * Phân trang trong bộ nhớ sau khi báo cáo đã lọc và gom nhóm đầy đủ.
 */
public final class ReportPaging {

    private ReportPaging() {
    }

    /**
     * Kiểm tra trước I/O; không tự sửa paging sai thành một trang hợp lệ khác.
     */
    public static void validate(int page, int size, BusinessState error) {
        if (page < 0 || size < 1 || size > Report.MAX_PAGE_SIZE) {
            throw new BusinessException(error);
        }
    }

    /**
     * Tính offset bằng long để page lớn không tràn int; trả trang rỗng khi vượt cuối.
     */
    public static <T> List<T> slice(List<T> entries, int page, int size) {
        long offset = (long) page * size;
        int start = (int) Math.min(offset, entries.size());
        int end = (int) Math.min(offset + size, entries.size());

        return List.copyOf(entries.subList(start, end));
    }

    public static long totalPages(long totalElements, int size) {
        return totalElements / size + (totalElements % size == 0 ? 0 : 1);
    }
}
