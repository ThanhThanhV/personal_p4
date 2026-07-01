package com.xdp.po.dto.response;

import com.xdp.po.model.DeliveryTerms;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.Serializable;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BaseDeliveryTerms implements Serializable {

    Long id;
    String code;
    String name;
    String type;
    String description;
    Integer status;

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
