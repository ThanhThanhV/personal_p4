package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.Builder;
import lombok.Value;

import java.math.BigDecimal;

@Value
@Builder
@Schema(description = "Projection dữ liệu ItemPriceProjectionDTO")
public class ItemPriceProjectionDTO implements ItemPriceProjection {
    @Schema(description = "ID item id")
    Long itemId;

    @Schema(description = "Mã item code")
    String itemCode;

    @Schema(description = "Thông tin unit")
    String unit;

    @Schema(description = "Thông tin purchase type")
    String purchaseType;

    @Schema(description = "Tên purchase name")
    String purchaseName;

    @Schema(description = "Mã purchase type code")
    String purchaseTypeCode;

    @Schema(description = "Tên purchase type name")
    String purchaseTypeName;

    @Schema(description = "ID unit cost")
    BigDecimal unitCost;

    @Schema(description = "Thông tin locked")
    Boolean locked;

    @Schema(description = "Thông tin source")
    String source;

    @Schema(description = "Thông tin source type")
    String sourceType;

    @Schema(description = "Thông tin supplier")
    String supplier;
}
