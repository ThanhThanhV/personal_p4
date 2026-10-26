package com.xdp.po.report.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.experimental.SuperBuilder;
import lombok.Getter;

import java.util.List;

/**
 * Nhóm nhà cung cấp dùng chung; mỗi báo cáo gắn kiểu dòng riêng qua generic R.
 */
@Getter
@SuperBuilder
public abstract class BaseSupplierReportGroup<R> {

    @Schema(description = "Mã nhà cung cấp; null với nhóm chưa xác định", nullable = true)
    private final String vendorCode;

    @Schema(description = "Tên nhà cung cấp từ danh mục hoặc nhãn chưa xác định theo locale")
    private final String vendorName;

    @Schema(description = "Toàn bộ chi tiết sau lọc của nhóm; không cắt nhóm qua hai trang")
    private final List<R> rows;
}
