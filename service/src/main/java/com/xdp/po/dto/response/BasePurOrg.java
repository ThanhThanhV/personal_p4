package com.xdp.po.dto.response;

import com.xdp.po.model.PurOrg;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.Serializable;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BasePurOrg implements Serializable {

    Long id;
    Long parentId;
    String code;
    String name;
    String type;
    String description;
    Integer status;

    public static BasePurOrg of(PurOrg purOrg) {
        return BasePurOrg.builder()
                .id(purOrg.getId())
                .parentId(purOrg.getParentId())
                .code(purOrg.getCode())
                .name(purOrg.getName())
                .type(purOrg.getType())
                .description(purOrg.getDescription())
                .status(purOrg.getStatus())
                .build();
    }

}
