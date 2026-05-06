package com.xdp.scm_po.sdk.dto;

import com.xdp.scm_po.sdk.dto.projection.PoGrInvUsageProjection;
import lombok.*;
import org.apache.commons.lang3.ObjectUtils;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PoGrInvUsageDTO {

    String poHeaderCode;
    Long poTransactionId;

    Long poItemId;
    Long poSiteId;
    Long poWarehouseId;
    String poUnit;
    Double poQuantity;

    // Tong GR da dung cua PO, da quy doi
    Double grQuantity;
    String grUnit;

    // Tong INV-GR da dung tu cac GR thuoc PO, da quy doi
    Double invQuantity;
    String invUnit;

    // String grHeaderCode;
    // Long grTransactionId;

    public static PoGrInvUsageDTO toDTO(PoGrInvUsageProjection p) {
        if (p == null) return null;

        return PoGrInvUsageDTO.builder()
                .poHeaderCode(p.getPoHeaderCode())
                .poTransactionId(p.getPoTransactionId())
                .poItemId(p.getPoItemId())
                .poSiteId(p.getPoSiteId())
                .poWarehouseId(p.getPoWarehouseId())
                .poUnit(p.getPoUnit())
                .poQuantity(p.getPoQuantity())
                .grQuantity(p.getGrQuantity())
                .grUnit(p.getGrUnit())
                .invQuantity(p.getInvQuantity())
                .invUnit(p.getInvUnit())
                // .grHeaderCode(p.getGrHeaderCode())
                // .grTransactionId(p.getGrTransactionId())
                .build();
    }

    public static List<PoGrInvUsageDTO> toDTO(List<PoGrInvUsageProjection> list) {
        if (ObjectUtils.isEmpty(list)) return List.of();
        return list.stream().map(PoGrInvUsageDTO::toDTO).toList();
    }

}
