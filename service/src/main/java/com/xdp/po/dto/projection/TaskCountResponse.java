package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Projection dữ liệu TaskCountResponse")
public interface TaskCountResponse {

    @Schema(description = "Thông tin count all")
    Long getCountAll();

    @Schema(description = "Thông tin count pending")
    Long getCountPending();

    @Schema(description = "Thông tin count approved")
    Long getCountApproved();

    @Schema(description = "ID count request")
    Long getCountRequest();

}
