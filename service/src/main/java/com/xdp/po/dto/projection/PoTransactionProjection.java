package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Projection dữ liệu PoTransactionProjection")
public interface PoTransactionProjection extends BaseTransactionInfo, BaseInfo, RefInfo, RemainingInfo {

    @Schema(description = "Ngày hoặc thời điểm promise date")
    Instant getPromiseDate();

    @Schema(description = "Thông tin tax type")
    String getTaxType();

    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal getTaxRate();

    @Schema(description = "ID tax amount")
    BigDecimal getTaxAmount();

    @Schema(description = "Giá trị tiền total amount after tax")
    BigDecimal getTotalAmountAfterTax();

    @Schema(description = "Ngày hoặc thời điểm used qty at time")
    BigDecimal getUsedQtyAtTime();

    @Schema(description = "Ngày hoặc thời điểm remain qty at time")
    BigDecimal getRemainQtyAtTime();

    Boolean getIsDiscountItem();

}
