package com.xdp.po.dto.response;

import com.xdp.po.model.PurGroup;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BasePurGroup implements Serializable {
    private Long id;
    private Long parentId;
    private String code;
    private String name;
    private String type;
    private String description;
    private Integer status;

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
