package com.xdp.po.dto.response;

import com.xdp.po.model.PurGroup;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.Serializable;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BasePurGroup implements Serializable {

    Long id;
    Long parentId;
    String code;
    String name;
    String type;
    String description;
    Integer status;

    public static BasePurGroup of(PurGroup purGroup) {
        return BasePurGroup.builder()
                .id(purGroup.getId())
                .parentId(purGroup.getParentId())
                .code(purGroup.getCode())
                .name(purGroup.getName())
                .type(purGroup.getType())
                .description(purGroup.getDescription())
                .status(purGroup.getStatus())
                .build();
    }

}
