package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Projection dữ liệu PrTransactionProjection")
public interface PrTransactionProjection extends BaseTransactionInfo, BaseInfo, RemainingInfo {

    @Schema(description = "Ngày hoặc thời điểm promise date")
    Instant getPromiseDate();

}
