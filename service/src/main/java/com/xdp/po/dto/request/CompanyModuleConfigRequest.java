package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Yêu cầu cấu hình module theo công ty")
public class CompanyModuleConfigRequest {

    /** Company được cấu hình (không phải company của admin gọi API). */
    @NotNull
    @Schema(description = "ID company id")
    private Long companyId;

    @NotBlank
    @Schema(description = "Mã module code")
    private String moduleCode;
}
