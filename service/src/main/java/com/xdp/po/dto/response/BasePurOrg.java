package com.xdp.po.dto.response;

import com.xdp.po.model.PurOrg;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BasePurOrg implements Serializable {
    private Long id;
    private Long parentId;
    private String code;
    private String name;
    private String type;
    private String description;
    private Integer status;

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
