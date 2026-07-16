package com.xdp.scm_po.sdk.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Projection thông tin PO/GR đã dùng cho hóa đơn")
public interface PoGrInvUsageProjection {

    @Schema(description = "Thông tin tolerance type")
    String getToleranceType();

    @Schema(description = "Tỷ lệ tolerance rate")
    BigDecimal getToleranceRate();

    @Schema(description = "Mã po header code")
    String getPoHeaderCode();

    @Schema(description = "ID po transaction id")
    Long getPoTransactionId();

    @Schema(description = "Mã po item code")
    String getPoItemCode();

    @Schema(description = "ID po item id")
    Long getPoItemId();

    @Schema(description = "Mã po site code")
    String getPoSiteCode();

    @Schema(description = "ID po site id")
    Long getPoSiteId();

    @Schema(description = "Mã po warehouse code")
    String getPoWarehouseCode();

    @Schema(description = "ID po warehouse id")
    Long getPoWarehouseId();

    @Schema(description = "Thông tin po unit")
    String getPoUnit();

    @Schema(description = "ID po quantity")
    BigDecimal getPoQuantity();

    @Schema(description = "Số lượng po max allowed quantity")
    BigDecimal getPoMaxAllowedQuantity();

    @Schema(description = "Số lượng po remaining quantity")
    BigDecimal getPoRemainingQuantity();

    @Schema(description = "Số lượng gr quantity")
    BigDecimal getGrQuantity();

    @Schema(description = "ID gr unit")
    String getGrUnit();

    @Schema(description = "Số lượng inv quantity")
    BigDecimal getInvQuantity();

    @Schema(description = "Thông tin inv unit")
    String getInvUnit();

}
