package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Thông tin loại cơ sở")
public class BaseType implements Serializable {

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    @Schema(description = "Trạng thái status")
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
