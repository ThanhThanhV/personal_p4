package com.xdp.scm_po.sdk.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Projection dữ liệu PurOrgProjection")
public interface PurOrgProjection {

    @Schema(description = "ID id")
    Long getId();

    @Schema(description = "ID parent id")
    Long getParentId();

    @Schema(description = "Mã code")
    String getCode();

    @Schema(description = "ID name")
    String getName();

    @Schema(description = "Ngày hoặc thời điểm description")
    String getDescription();

    @Schema(description = "Thông tin type")
    String getType();

    @Schema(description = "Trạng thái status")
    Integer getStatus();

    @Schema(description = "ID orgs")
    List<Long> getOrgs();

    @Schema(description = "ID pur group id")
    Long getPurGroupId();

    @Schema(description = "Ngày hoặc thời điểm has permission")
    Boolean getHasPermission();
}
