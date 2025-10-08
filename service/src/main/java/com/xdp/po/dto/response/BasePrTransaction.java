package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.model.PrTransaction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class BasePrTransaction {

    Long id;

    Long prHeaderId;

    Long itemId;

    String unitBase;

    Double unitCost;

    Double quantity;

    String description;

    Integer status;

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
