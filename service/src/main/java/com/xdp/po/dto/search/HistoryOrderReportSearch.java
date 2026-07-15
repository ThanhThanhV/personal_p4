package com.xdp.po.dto.search;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Bộ lọc báo cáo lịch sử mua hàng")
public class HistoryOrderReportSearch extends BasicSearch {
    @Schema(description = "Mã supplier codes")
    Set<String> supplierCodes; // Nhà cung cấp

    Set<String> currencies; // Loại tiền

    Set<String> types; // Loại đơn mua hàng

    Set<Integer> statuses; // Trạng thái đơn
}
