package com.xdp.scm_po.sdk.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Projection dữ liệu PurGroupProjection")
public interface PurGroupProjection {

    @Schema(description = "ID id")
    Long getId();

    @Schema(description = "Mã code")
    String getCode();

    @Schema(description = "Tên name")
    String getName();

    @Schema(description = "ID status")
    Integer getStatus();

    @Schema(description = "Ngày hoặc thời điểm description")
    String getDescription();

    @Schema(description = "Ngày hoặc thời điểm has permission")
    Boolean getHasPermission();
}
