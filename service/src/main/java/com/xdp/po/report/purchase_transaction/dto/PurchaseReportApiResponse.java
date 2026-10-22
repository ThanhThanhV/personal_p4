package com.xdp.po.report.purchase_transaction.dto;

import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.PageResponse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Chỉ mô tả envelope OpenAPI hiện hữu; runtime vẫn dùng ResponseUtils như các API PO khác.
 */
public final class PurchaseReportApiResponse {

    private PurchaseReportApiResponse() {
    }

    @Schema(name = "PurchaseTransactionPoCodesEnvelope", description = "Envelope thành công; data.content là các chuỗi mã PO để UI chọn và truyền vào poCodes")
    public static class PoCodes extends BaseResponse<PageResponse<String>> {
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
            name = "PurchaseTransactionErrorEnvelope", description = "Envelope lỗi: lỗi nguồn giữ mã/thông báo Kho hoặc MD, kèm [tên dịch vụ] và API; code được thêm prefix PO theo cấu hình chung. Lỗi kết nối/envelope được dịch en/vi/lo"
    )
    public static class Error extends BaseResponse<Void> {
    }
}
