package com.xdp.po.report.purchase_transaction.dto;

import com.xdp.po.report.common.dto.BaseGroupedReportResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Tái sử dụng quy tắc phân trang/totals; một phần tử groups là một nhà cung cấp đầy đủ chi tiết.
 */
@Schema(description = "Phân trang theo nhà cung cấp, mỗi nhóm trả đủ dòng sau lọc")
public final class PurchaseTransactionReportResponse extends BaseGroupedReportResponse<PurchaseTransactionReportGroup> {

    public PurchaseTransactionReportResponse(List<PurchaseTransactionReportGroup> groups, int page, int size) {
        super(groups, page, size, group -> group.getRows().size());
    }
}
