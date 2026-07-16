package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Thông tin nhóm mua hàng cơ sở")
public class BasePurGroup implements Serializable {

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "ID parent id")
    Long parentId;

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    @Schema(description = "ID status")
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
