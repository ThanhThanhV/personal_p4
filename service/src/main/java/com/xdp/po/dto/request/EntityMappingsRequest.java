package com.xdp.po.dto.request;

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
public class EntityMappingsRequest {

    Long id;

    @NotNull(message = "sourceId is required")
    Long sourceId;

    @NotNull(message = "sourceType is required")
    String sourceType;

    @NotNull(message = "targetId is required")
    Long targetId;

    @NotNull(message = "targetType is required")
    String targetType;

    String relationType;
}

