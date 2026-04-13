package com.xdp.po.dto.response;

import com.xdp.po.model.PurType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BaseType implements Serializable {

    private Long id;
    private String code;
    private String name;
    private String type;
    private String description;
    private Integer status;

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
