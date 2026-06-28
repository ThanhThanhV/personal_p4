package com.xdp.po.dto.response;

import com.xdp.po.model.Category;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.Serializable;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BaseCategory implements Serializable {

    Long id;
    String code;
    String name;
    String type;
    Integer status;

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
