package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
public class EntityMappingsRequest {
    private Long id;
    
    @NotNull(message = "sourceId is required")
    private Long sourceId;
    
    @NotNull(message = "sourceType is required")
    private String sourceType;
    
    @NotNull(message = "targetId is required")
    private Long targetId;
    
    @NotNull(message = "targetType is required")
    private String targetType;
    
    private String relationType;
}

