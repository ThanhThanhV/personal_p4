package com.xdp.po.dto.response;

import com.xdp.po.model.PurType;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.Serializable;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BaseType implements Serializable {

    Long id;
    String code;
    String name;
    String type;
    String description;
    Integer status;

    public static BaseType of(PurType type) {
        return BaseType.builder()
                .id(type.getId())
                .code(type.getCode())
                .name(type.getName())
                .type(type.getType())
                .description(type.getDescription())
                .status(type.getStatus())
                .build();
    }

}
