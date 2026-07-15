package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Projection dữ liệu GrTransactionProjection")
public interface GrTransactionProjection extends BaseTransactionInfo, BaseInfo, RefInfo, RemainingInfo {

    @Schema(description = "Ngày hoặc thời điểm used qty at time")
    BigDecimal getUsedQtyAtTime();

    @Schema(description = "Ngày hoặc thời điểm remain qty at time")
    BigDecimal getRemainQtyAtTime();

}
