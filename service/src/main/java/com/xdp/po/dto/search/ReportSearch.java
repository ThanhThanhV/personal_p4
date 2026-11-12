package com.xdp.po.dto.search;

import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Set;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Schema(description = "Bộ lọc báo cáo mua hàng")
public class ReportSearch extends BasicSearch {

    @Schema(description = "Danh sách ID nhân viên yêu cầu", example = "[101, 102]")
    Set<Long> empIds;

    @Schema(description = "Danh sách ID bộ phận yêu cầu", example = "[201, 202]")
    Set<Long> orgIds;

    @Schema(description = "Danh sách mã nhà cung cấp", example = "[\"VENDOR-001\", \"VENDOR-002\"]")
    Set<String> vendorCodes;

    @Schema(description = "Danh sách mã tiền tệ", example = "[\"VND\", \"USD\"]")
    Set<String> currencyCodes;

    @Schema(description = "Danh sách ID kho", example = "[301, 302]")
    List<Long> warehouseIds;

    @Schema(description = "Danh sách ID mặt hàng", example = "[401, 402]")
    List<Long> itemIds;
}
