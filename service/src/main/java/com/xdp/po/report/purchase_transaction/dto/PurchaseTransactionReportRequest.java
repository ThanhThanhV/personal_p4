package com.xdp.po.report.purchase_transaction.dto;

import com.xdp.po.report.common.dto.BaseItemReportRequest;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Kế thừa ngày/hàng; chỉ bổ sung filter thuộc nghiệp vụ giao dịch mua hàng.
 */
@Getter
@Setter
@Schema(description = "Bộ lọc thống kê giao dịch mua hàng; ngày chứng từ bao gồm cả hai mốc")
public class PurchaseTransactionReportRequest extends BaseItemReportRequest {

    @ArraySchema(
            arraySchema = @Schema(
                    description = "Để trống lấy các loại của ApplicationConstants.Report.PURCHASE_TRANSACTION_TYPES",
                    example = "[\"GR\",\"ADJ-IN\",\"ADJ-OUT\",\"TRANSFER\"]"
            ),
            schema = @Schema(type = "string")
    )
    private List<String> transactions;

    @Schema(
            description = "Danh sách nhiều mã PO chính xác, kết hợp OR trong mảng; UI lấy lựa chọn từ GET /report-v2/purchase-transactions/po-codes. Trim/khử trùng, không tìm chứa; để trống lấy tất cả PO. Các bộ lọc khác kết hợp AND. Luôn loại nguồn không có PO; điều chỉnh/điều chuyển lọc theo PO của GR nguồn",
            example = "[\"PO-2026-10-16-000692\",\"PO-2026-10-16-000693\"]"
    )
    private List<String> poCodes;

    @Schema(
            description = "Danh sách mã nhà cung cấp do FE chọn từ nghiệp vụ danh mục và truyền vào; OR trong mảng và AND với poCodes/hàng/ngày/loại giao dịch. Trim/khử trùng/bỏ null, rỗng, #; trống lấy tất cả. Lọc theo nhà cung cấp của GR nguồn, ưu tiên snapshot GR rồi fallback supplier PO; áp dụng cả điều chỉnh/điều chuyển",
            example = "[\"NCC001\",\"NCC002\"]"
    )
    private List<String> vendorCodes;

    @Schema(description = "Danh sách ID nhà cung cấp, OR trong mảng và AND với vendorCodes/các bộ lọc khác. PO/GR chỉ lưu mã nên ID được ghép qua MD theo batch sau khi xác định nguồn PO. ID phải dương; bỏ null/khử trùng, rỗng không giới hạn", example = "[2001,2002]")
    private List<Long> vendorIds;
}
