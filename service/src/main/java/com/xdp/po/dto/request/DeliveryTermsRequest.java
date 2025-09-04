package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class DeliveryTermsRequest {
    private Long id;
    private String code;
    private String name;
    private String type;
    private String description;
    private Map<String, Object> locale;
    @Builder.Default
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;
}
