package com.xdp.scm_po.sdk.dto;

import com.xdp.scm_po.sdk.dto.projection.PoGrInvUsageProjection;
import lombok.*;

import java.util.Date;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PoGrInvUsageDTO {

    // PO
    private String poHeaderCode;
    private Long poTransactionId;
    private Long poItemId;
    private Long poSiteId;
    private Long poWarehouseId;
    private String poUnit;
    private Double poQuantity;

    // GR
    private String grHeaderCode;
    private Long grTransactionId;
    private Double grQuantity;
    private String grUnit;
    private Double grBaseQuantity;
    private String grBaseUnit;
    private Date grCreateDate;

    // INV-GR
    private String invHeaderCode;
    private Long invTransactionId;
    private Double invQuantity;
    private String invUnit;
    private Double invBaseQuantity;
    private String invBaseUnit;
    private Date invCreateDate;

    // MAP FROM PROJECTION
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

                .grHeaderCode(p.getGrHeaderCode())
                .grTransactionId(p.getGrTransactionId())
                .grQuantity(p.getGrQuantity())
                .grUnit(p.getGrUnit())
                .grBaseQuantity(p.getGrBaseQuantity())
                .grBaseUnit(p.getGrBaseUnit())
                .grCreateDate(p.getGrCreateDate())

                .invHeaderCode(p.getInvHeaderCode())
                .invTransactionId(p.getInvTransactionId())
                .invQuantity(p.getInvQuantity())
                .invUnit(p.getInvUnit())
                .invBaseQuantity(p.getInvBaseQuantity())
                .invBaseUnit(p.getInvBaseUnit())
                .invCreateDate(p.getInvCreateDate())
                .build();
    }

    // MAP LIST
    public static List<PoGrInvUsageDTO> toDTO(List<PoGrInvUsageProjection> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return list.stream()
                .map(PoGrInvUsageDTO::toDTO)
                .toList();
    }

}