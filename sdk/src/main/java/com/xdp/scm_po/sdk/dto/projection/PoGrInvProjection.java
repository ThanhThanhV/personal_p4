package com.xdp.scm_po.sdk.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Projection thông tin liên kết PO/GR/hóa đơn")
public interface PoGrInvProjection {
    // PO
    @Schema(description = "Mã po header code")
    String getPoHeaderCode();

    @Schema(description = "ID po transaction id")
    Long getPoTransactionId();

    @Schema(description = "Mã po item code")
    String getPoItemCode();

    @Schema(description = "Mã po site code")
    String getPoSiteCode();

    @Schema(description = "Mã po warehouse code")
    String getPoWarehouseCode();

    @Schema(description = "Thông tin po unit")
    String getPoUnit();

    @Schema(description = "ID po quantity")
    BigDecimal getPoQuantity();

    // GR
    @Schema(description = "Mã gr header code")
    String getGrHeaderCode();

    @Schema(description = "ID gr transaction id")
    Long getGrTransactionId();

    @Schema(description = "Số lượng gr quantity")
    BigDecimal getGrQuantity();

    @Schema(description = "Thông tin gr unit")
    String getGrUnit();

    @Schema(description = "Số lượng gr base quantity")
    BigDecimal getGrBaseQuantity();

    @Schema(description = "Đơn vị tính cơ sở của phiếu nhập kho")
    String getGrBaseUnit();

    @Schema(description = "Thời điểm tạo phiếu nhập kho")
    Instant getGrCreateDate();

    // INV_GR
    @Schema(description = "ID inv header code")
    String getInvHeaderCode();

    @Schema(description = "ID inv transaction id")
    Long getInvTransactionId();

    @Schema(description = "Số lượng inv quantity")
    BigDecimal getInvQuantity();

    @Schema(description = "Thông tin inv unit")
    String getInvUnit();

    @Schema(description = "Số lượng inv base quantity")
    BigDecimal getInvBaseQuantity();

    @Schema(description = "Đơn vị tính cơ sở của hóa đơn")
    String getInvBaseUnit();

    @Schema(description = "Thời điểm tạo hóa đơn")
    Instant getInvCreateDate();
}
