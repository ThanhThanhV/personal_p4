package com.xdp.po.dto.search;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReportSearch extends BasicSearch {
    Set<Long> empIds; // Người yêu cầu
    Set<Long> orgIds; // Bộ phận yêu cầu
    Set<String> vendorCodes; // Mã nhà cung cấp
    Set<String> currencyCodes; // Loại tiền tệ
}

