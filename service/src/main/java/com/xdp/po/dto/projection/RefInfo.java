package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Projection dữ liệu RefInfo")
public interface RefInfo {

    @Schema(description = "ID ref id")
    Long getRefId();

    @Schema(description = "Mã ref code")
    String getRefCode();

    @Schema(description = "Mã ref header code")
    String getRefHeaderCode();

}

