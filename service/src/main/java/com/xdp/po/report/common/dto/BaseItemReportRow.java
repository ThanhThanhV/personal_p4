package com.xdp.po.report.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.experimental.SuperBuilder;
import lombok.Getter;

/**
 * Bổ sung cột hàng hóa và đơn vị; báo cáo không có mặt hàng chỉ cần kế thừa base chứng từ.
 */
@Getter
@SuperBuilder
public abstract class BaseItemReportRow extends BaseDocumentReportRow {

    @Schema(description = "Mã hàng", example = "SPN001")
    private final String itemCode;

    @Schema(description = "Tên hàng")
    private final String itemName;

    @Schema(description = "Mã đơn vị của số lượng hiển thị", example = "KG")
    private final String unit;

    @Schema(description = "Tên đơn vị từ danh mục; fallback mã khi thiếu tên", example = "Kg")
    private final String unitName;
}
