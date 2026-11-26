package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Nhom mua hang
@Schema(description = "Nhóm mua hàng")
public class PurGroupDTO extends XDPBaseDTO {

    @Schema(description = "ID parent id")
    Long parentId;

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    @Schema(description = "ID description")
    String description;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Thông tin orgs")
    List<Long> orgs;

    @Schema(description = "Thông tin involves")
    Map<String, List<String>> involves;

    public PurGroupDTO(
            Long id, String code, String name, String type, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }
}
