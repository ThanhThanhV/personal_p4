package com.xdp.po.report.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.experimental.SuperBuilder;
import lombok.Getter;

import java.math.BigDecimal;

/**
 * Các cột lượng/tiền cho báo cáo hàng hóa có định giá.
 * Base chỉ chứa dữ liệu; công thức, dấu và cách phân bổ do báo cáo cụ thể quyết định.
 */
@Getter
@SuperBuilder
public abstract class BaseItemAmountReportRow extends BaseItemReportRow {

    @Schema(description = "Số lượng có dấu, theo đúng đơn vị của dòng; giao dịch chỉ tiền có thể bằng 0")
    private final BigDecimal quantity;

    @Schema(description = "Đơn giá cùng đơn vị hiển thị; có thể null khi lượng bằng 0")
    private final BigDecimal unitPrice;

    @Schema(description = "Thành tiền có dấu của dòng theo quy tắc báo cáo")
    private final BigDecimal amount;

    @Schema(description = "Mã tiền tệ; không tự quy đổi hoặc cộng chéo tiền tệ", example = "VND")
    private final String currency;
}
