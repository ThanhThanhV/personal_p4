package com.xdp.po.dto.search;

import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Schema(description = "Bộ lọc báo cáo lịch sử mua hàng")
public class HistoryOrderReportSearch extends BasicSearch {

    @Schema(description = "Danh sách mã nhà cung cấp", example = "[\"VENDOR-001\", \"VENDOR-002\"]")
    Set<String> supplierCodes;

    @Schema(description = "Danh sách mã tiền tệ", example = "[\"VND\", \"USD\"]")
    Set<String> currencies;

    @Schema(description = "Danh sách loại đơn mua hàng", example = "[\"STANDARD\", \"SERVICE\"]")
    Set<String> types;

    @Schema(description = "Danh sách trạng thái đơn mua hàng", example = "[1, 2]")
    Set<Integer> statuses;
}
