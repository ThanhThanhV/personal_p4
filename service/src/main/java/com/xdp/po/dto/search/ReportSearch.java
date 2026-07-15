package com.xdp.po.dto.search;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Bộ lọc báo cáo mua hàng")
public class ReportSearch extends BasicSearch {
    @Schema(description = "ID emp ids")
    Set<Long> empIds; // Người yêu cầu

    Set<Long> orgIds; // Bộ phận yêu cầu

    Set<String> vendorCodes; // Mã nhà cung cấp

    Set<String> currencyCodes; // Loại tiền tệ
}

