package com.xdp.po.report.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Báo cáo theo mặt hàng kế thừa khoảng ngày và bộ lọc ID/mã/tên hàng.
 */
@Getter
@Setter
public abstract class BaseItemReportRequest extends BaseDateReportRequest {

    @Schema(description = "Danh sách ID hàng chính xác đã lưu trên PO/GR; OR trong mảng, AND với itemCodes nếu cùng truyền. Rỗng không giới hạn; ID phải dương, bỏ null/khử trùng", example = "[1001,1002]")
    private List<Long> itemIds;

    @Schema(description = "Danh sách mã hàng chính xác; rỗng không giới hạn hàng")
    private List<String> itemCodes;

    @Schema(description = "Tìm chứa trong mã hoặc tên hàng, không phân biệt hoa thường")
    private String itemKeyword;
}
