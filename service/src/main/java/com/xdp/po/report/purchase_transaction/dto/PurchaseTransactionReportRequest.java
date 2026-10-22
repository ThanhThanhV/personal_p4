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

    @Schema(description = "Danh sách số PO chính xác; để trống lấy tất cả PO. Luôn loại GR không có PO và các phát sinh theo lô của GR đó; điều chỉnh/điều chuyển lọc theo PO của GR nguồn")
    private List<String> poCodes;
}
