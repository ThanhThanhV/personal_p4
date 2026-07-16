package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PROTECTED)
@Schema(description = "Thông tin cơ sở dùng chung cho DTO SCM PO")
public class XDPBaseDTO {

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "ID company id")
    Long companyId;

    @Schema(description = "ID version")
    Long version;

    @Schema(description = "Ngày hoặc thời điểm create date")
    Instant createDate;

    @Schema(description = "Ngày hoặc thời điểm modified date")
    Instant modifiedDate;

    @Schema(description = "Trạng thái status")
    Integer status;

    @Schema(description = "ID create by")
    String createBy;

    @Schema(description = "Thông tin update by")
    String updateBy;

    @Schema(description = "Cờ xác định is new")
    boolean isNew;

    public void setAuditFields(Long companyId, Instant createDate, String createBy,
                               Instant modifiedDate, String updateBy, Long version, Integer status) {
        this.companyId = companyId;
        this.createDate = createDate;
        this.createBy = createBy;
        this.modifiedDate = modifiedDate;
        this.updateBy = updateBy;
        this.version = version;
        this.status = status;
    }

}
