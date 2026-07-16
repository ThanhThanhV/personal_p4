package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.scm_po.sdk.dto.projection.PoGrInvUsageProjection;
import lombok.*;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin PO/GR đã sử dụng cho hóa đơn")
public class PoGrInvUsageDTO {

    @Schema(description = "Thông tin tolerance type")
    String toleranceType;

    @Schema(description = "Tỷ lệ tolerance rate")
    BigDecimal toleranceRate;

    @Schema(description = "Mã po header code")
    String poHeaderCode;

    @Schema(description = "ID po transaction id")
    Long poTransactionId;

    @Schema(description = "ID po item id")
    Long poItemId;

    @Schema(description = "Mã po item code")
    String poItemCode;

    @Schema(description = "ID po site id")
    Long poSiteId;

    @Schema(description = "Mã po site code")
    String poSiteCode;

    @Schema(description = "ID po warehouse id")
    Long poWarehouseId;

    @Schema(description = "Mã po warehouse code")
    String poWarehouseCode;

    @Schema(description = "ID po unit")
    String poUnit;

    @Schema(description = "Số lượng po quantity")
    BigDecimal poQuantity;

    @Schema(description = "Số lượng po max allowed quantity")
    BigDecimal poMaxAllowedQuantity;

    @Schema(description = "Số lượng po remaining quantity")
    BigDecimal poRemainingQuantity;

    // Tong GR da dung cua PO, da quy doi
    @Schema(description = "Số lượng gr quantity")
    BigDecimal grQuantity;

    @Schema(description = "Thông tin gr unit")
    String grUnit;

    // Tong INV-GR da dung tu cac GR thuoc PO, da quy doi
    @Schema(description = "ID inv quantity")
    BigDecimal invQuantity;

    @Schema(description = "Thông tin inv unit")
    String invUnit;

    public static PoGrInvUsageDTO toDTO(PoGrInvUsageProjection p) {
        if (p == null) return null;

        return PoGrInvUsageDTO.builder()
                .toleranceType(p.getToleranceType())
                .toleranceRate(p.getToleranceRate())
                .poHeaderCode(p.getPoHeaderCode())
                .poTransactionId(p.getPoTransactionId())
                .poItemCode(p.getPoItemCode())
                .poItemId(p.getPoItemId())
                .poSiteCode(p.getPoSiteCode())
                .poSiteId(p.getPoSiteId())
                .poWarehouseCode(p.getPoWarehouseCode())
                .poWarehouseId(p.getPoWarehouseId())
                .poUnit(p.getPoUnit())
                .poQuantity(p.getPoQuantity())
                .poMaxAllowedQuantity(p.getPoMaxAllowedQuantity())
                .poRemainingQuantity(p.getPoRemainingQuantity())
                .grQuantity(p.getGrQuantity())
                .grUnit(p.getGrUnit())
                .invQuantity(p.getInvQuantity())
                .invUnit(p.getInvUnit())
                .build();
    }

    public static List<PoGrInvUsageDTO> toDTO(List<PoGrInvUsageProjection> list) {
        if (ObjectUtils.isEmpty(list)) return List.of();
        return list.stream().map(PoGrInvUsageDTO::toDTO).toList();
    }

}
