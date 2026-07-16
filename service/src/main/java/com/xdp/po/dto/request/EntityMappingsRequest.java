package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Yêu cầu ánh xạ thực thể")
public class EntityMappingsRequest {

    @Schema(description = "ID id")
    Long id;

    @NotNull(message = "sourceId is required")
    @Schema(description = "ID source id")
    Long sourceId;

    @NotNull(message = "sourceType is required")
    @Schema(description = "ID source type")
    String sourceType;

    @NotNull(message = "targetId is required")
    @Schema(description = "ID target id")
    Long targetId;

    @NotNull(message = "targetType is required")
    @Schema(description = "Thông tin target type")
    String targetType;

    @Schema(description = "ID relation type")
    String relationType;
}

