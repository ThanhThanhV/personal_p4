package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.model.PrTransaction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BasePrTransaction {

    private Long id;
    private Long prHeaderId;
    private Long itemId;
    private String unitBase;
    private Double unitCost;
    private Double quantity;

    private Map<String, Object> description;
    private Integer status;

    public static BasePrTransaction of(PrTransaction entity) {
        return BasePrTransaction.builder()
                .id(entity.getId())
                .prHeaderId(entity.getPrHeaderId())
                .itemId(entity.getItemId())
                .unitBase(entity.getUnitBase())
                .unitCost(entity.getUnitCost())
                .quantity(entity.getQuantity())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .build();
    }
}
