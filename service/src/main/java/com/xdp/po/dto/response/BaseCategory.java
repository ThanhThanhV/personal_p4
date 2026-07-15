package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Thông tin danh mục cơ sở")
public class BaseCategory implements Serializable {

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Trạng thái status")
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
