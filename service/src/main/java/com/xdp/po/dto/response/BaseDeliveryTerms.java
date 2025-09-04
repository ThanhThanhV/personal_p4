package com.xdp.po.dto.response;

import com.xdp.po.model.DeliveryTerms;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BaseDeliveryTerms implements Serializable {
    private Long id;
    private String code;
    private String name;
    private String type;
    private String description;
    private Integer status;

    public static BaseDeliveryTerms of(DeliveryTerms deliveryTerms) {
        return BaseDeliveryTerms.builder()
                .id(deliveryTerms.getId())
                .code(deliveryTerms.getCode())
                .name(deliveryTerms.getName())
                .type(deliveryTerms.getType())
                .description(deliveryTerms.getDescription())
                .status(deliveryTerms.getStatus())
                .build();
    }
}
