package com.xdp.po.report.common.dto;

import com.xdp.po.report.common.ReportPaging;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;

import java.util.function.ToLongFunction;
import java.util.List;

/**
 * Bảng báo cáo phân trang theo nhóm, dùng chung cho nhóm supplier hoặc các nhóm khác.
 * Nhận đủ nhóm sau lọc rồi mới cắt trang để totals không phụ thuộc trang đang xem.
 */
@Getter
public abstract class BaseGroupedReportResponse<G> {

    @Schema(description = "Các nhóm của trang hiện tại; mỗi nhóm giữ đủ chi tiết")
    private final List<G> groups;

    @Schema(description = "Trang nhóm, bắt đầu từ 0")
    private final int page;

    @Schema(description = "Số nhóm mỗi trang")
    private final int size;

    @Schema(description = "Tổng nhóm sau toàn bộ bộ lọc, trước phân trang")
    private final long totalElements;

    @Schema(description = "Tổng trang nhóm")
    private final long totalPages;

    @Schema(description = "Tổng dòng chi tiết của tất cả nhóm sau lọc, trước phân trang")
    private final long totalRows;

    protected BaseGroupedReportResponse(
            List<G> allGroups,
            int page,
            int size,
            ToLongFunction<G> rowCount
    ) {
        this.groups = ReportPaging.slice(allGroups, page, size);
        this.page = page;
        this.size = size;
        this.totalElements = allGroups.size();
        this.totalPages = ReportPaging.totalPages(totalElements, size);
        this.totalRows = allGroups.stream().mapToLong(rowCount).sum();
    }
}
