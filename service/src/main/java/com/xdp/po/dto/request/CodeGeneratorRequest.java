package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Deprecated
@Schema(description = "Yêu cầu sinh mã chứng từ")
public class CodeGeneratorRequest {

    @NotBlank(message = "Entity is required")
    @Schema(description = "Thông tin entity")
    String entity;

    @Builder.Default
    @Schema(description = "Thông tin type")
    String type = "DEFAULT";

    @Schema(description = "ID pattern")
    String pattern;

    @Schema(description = "Thông tin reset")
    String reset;

    @Schema(description = "Thông tin policy")
    String policy;

    @Schema(description = "Thông tin seq")
    Long seq;

    @Builder.Default
    @Schema(description = "ID init seq")
    Long initSeq = 0L;

    @NotNull(message = "Min sequence length is required")
    @Schema(description = "Thông tin min seq length")
    Integer minSeqLength;

    @NotNull(message = "Max sequence is required")
    @Schema(description = "Thông tin max seq")
    Long maxSeq;

    @Schema(description = "ID status")
    Integer status;

    public String getPattern() {
        if (pattern != null) {
            return pattern.toUpperCase();
        }
        return null;
    }

}
