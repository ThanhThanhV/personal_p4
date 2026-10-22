package com.xdp.po.report.purchase_transaction.dto;

import com.xdp.lib.dto.BaseResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Chỉ mô tả envelope OpenAPI hiện hữu; runtime vẫn dùng ResponseUtils như các API PO khác.
 */
public final class PurchaseReportApiResponse {

    private PurchaseReportApiResponse() {
    }

    @Schema(name = "PurchaseTransactionSearchEnvelope", description = "Envelope thành công, data là trang nhà cung cấp")
    public static class Search extends BaseResponse<PurchaseTransactionReportResponse> {
    }

    @Schema(
            name = "PurchaseTransactionExportEnvelope", description = "Envelope thành công, data là toàn bộ nhóm nhà cung cấp"
    )
    public static class Export extends BaseResponse<List<PurchaseTransactionReportGroup>> {
    }

    @Schema(
            name = "PurchaseTransactionErrorEnvelope", description = "Envelope lỗi, code/message theo Accept-Language en/vi/lo"
    )
    public static class Error extends BaseResponse<Void> {
    }
}
