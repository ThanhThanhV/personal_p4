package com.xdp.po.dto.search;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class HistoryOrderReportSearch extends BasicSearch {
    Set<String> supplierCodes; // Nhà cung cấp
    Set<String> currencies; // Loại tiền
    Set<String> types; // Loại đơn mua hàng
    Set<Integer> statuses; // Trạng thái đơn
}
