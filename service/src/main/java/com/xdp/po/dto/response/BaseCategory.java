package com.xdp.po.dto.response;

import com.xdp.po.model.Category;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BaseCategory implements Serializable {
    private Long id;
    private String code;
    private String name;
    private String type;
    private Integer status;

    public static BaseCategory of(Category category) {
        return BaseCategory.builder()
                .id(category.getId())
                .code(category.getCode())
                .name(category.getName())
                .type(category.getType())
                .status(category.getStatus())
                .build();

    }
}
