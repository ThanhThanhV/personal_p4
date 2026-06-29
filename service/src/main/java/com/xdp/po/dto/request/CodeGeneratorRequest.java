package com.xdp.po.dto.request;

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
public class CodeGeneratorRequest {

    @NotBlank(message = "Entity is required")
    String entity;

    @Builder.Default
    String type = "DEFAULT";

    String pattern;

    String reset;

    String policy;

    Long seq;

    @Builder.Default
    Long initSeq = 0L;

    @NotNull(message = "Min sequence length is required")
    Integer minSeqLength;

    @NotNull(message = "Max sequence is required")
    Long maxSeq;

    Integer status;

    public String getPattern() {
        if (pattern != null) {
            return pattern.toUpperCase();
        }
        return null;
    }

}
