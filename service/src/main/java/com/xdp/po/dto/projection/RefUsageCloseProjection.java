package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Projection dữ liệu RefUsageCloseProjection")
public interface RefUsageCloseProjection {

    @Schema(description = "Mã source code")
    String getSourceCode();

    @Schema(description = "Thông tin source type")
    String getSourceType();

    @Schema(description = "ID source trans id")
    Long getSourceTransId();

    @Schema(description = "ID unit")
    String getUnit();

    @Schema(description = "Thông tin tolerance type")
    String getToleranceType();

    @Schema(description = "Tỷ lệ tolerance rate")
    BigDecimal getToleranceRate();

    @Schema(description = "Số lượng source quantity")
    BigDecimal getSourceQuantity();

    @Schema(description = "ID used quantity")
    BigDecimal getUsedQuantity();

    @Schema(description = "Số lượng max allowed quantity")
    BigDecimal getMaxAllowedQuantity();

    @Schema(description = "Số lượng remain quantity")
    BigDecimal getRemainQuantity();

}
