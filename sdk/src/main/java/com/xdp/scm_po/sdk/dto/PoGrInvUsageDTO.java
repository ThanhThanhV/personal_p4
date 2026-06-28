package com.xdp.scm_po.sdk.dto;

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
public class PoGrInvUsageDTO {

    String toleranceType;
    BigDecimal toleranceRate;

    String poHeaderCode;
    Long poTransactionId;

    String poItemCode;
    String poSiteCode;
    String poWarehouseCode;
    String poUnit;
    BigDecimal poQuantity;
    BigDecimal poMaxAllowedQuantity;
    BigDecimal poRemainingQuantity;

    // Tong GR da dung cua PO, da quy doi
    BigDecimal grQuantity;
    String grUnit;

    // Tong INV-GR da dung tu cac GR thuoc PO, da quy doi
    BigDecimal invQuantity;
    String invUnit;

    public static PoGrInvUsageDTO toDTO(PoGrInvUsageProjection p) {
        if (p == null) return null;

        return PoGrInvUsageDTO.builder()
                .toleranceType(p.getToleranceType())
                .toleranceRate(p.getToleranceRate())
                .poHeaderCode(p.getPoHeaderCode())
                .poTransactionId(p.getPoTransactionId())
                .poItemCode(p.getPoItemCode())
                .poSiteCode(p.getPoSiteCode())
                .poWarehouseCode(p.getPoWarehouseCode())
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
