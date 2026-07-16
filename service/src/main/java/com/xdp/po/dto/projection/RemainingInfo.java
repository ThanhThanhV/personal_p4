package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Projection dữ liệu RemainingInfo")
public interface RemainingInfo {

    /* Info Remaining */
    @Schema(description = "Số lượng total quantity")
    BigDecimal getTotalQuantity();

    @Schema(description = "Số lượng draft quantity")
    BigDecimal getDraftQuantity();

    @Schema(description = "Số lượng used quantity")
    BigDecimal getUsedQuantity();

    @Schema(description = "ID other draft quantity")
    BigDecimal getOtherDraftQuantity();

    @Schema(description = "Số lượng other used quantity")
    BigDecimal getOtherUsedQuantity();

    @Schema(description = "Số lượng remaining quantity")
    BigDecimal getRemainingQuantity();

    @Schema(description = "Số lượng max allowed quantity")
    BigDecimal getMaxAllowedQuantity();

}
