package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Projection dữ liệu ItemPriceProjection")
public interface ItemPriceProjection {

    @Schema(description = "Mã item code")
    String getItemCode();

    @Schema(description = "ID item id")
    Long getItemId();

    @Schema(description = "Thông tin unit")
    String getUnit();

    @Schema(description = "ID purchase type")
    String getPurchaseType();

    @Schema(description = "Tên purchase name")
    String getPurchaseName();

    @Schema(description = "Mã purchase type code")
    String getPurchaseTypeCode();

    @Schema(description = "Tên purchase type name")
    String getPurchaseTypeName();

    @Schema(description = "ID unit cost")
    BigDecimal getUnitCost();

    @Schema(description = "Thông tin locked")
    Boolean getLocked();

    @Schema(description = "Thông tin source")
    String getSource();

    @Schema(description = "Thông tin source type")
    String getSourceType();

    @Schema(description = "ID supplier")
    String getSupplier();

}
