package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Projection dữ liệu BaseInfo")
public interface BaseInfo {

    /* Info Audit */
    @Schema(description = "ID company id")
    Long getCompanyId();

    @Schema(description = "Ngày hoặc thời điểm create date")
    Instant getCreateDate();

    @Schema(description = "Thông tin create by")
    String getCreateBy();

    @Schema(description = "ID modified date")
    Instant getModifiedDate();

    @Schema(description = "Thông tin update by")
    String getUpdateBy();

    @Schema(description = "Ngày hoặc thời điểm version")
    Long getVersion();

    @Schema(description = "Trạng thái status")
    Integer getStatus();

}

