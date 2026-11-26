package com.xdp.scm_po.sdk.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.scm_po.sdk.dto.PurchasingCatalogEntry;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.Serializable;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Thông tin tổ chức mua hàng cơ sở")
public class BasePurOrg implements Serializable {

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

    public static BasePurOrg of(PurchasingCatalogEntry purOrg) {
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
