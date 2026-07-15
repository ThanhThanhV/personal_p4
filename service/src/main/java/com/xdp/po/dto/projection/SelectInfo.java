package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Projection dữ liệu SelectInfo")
public interface SelectInfo {

    @Schema(description = "Thông tin key")
    String getKey();

    @Schema(description = "Thông tin value")
    String getValue();

}
