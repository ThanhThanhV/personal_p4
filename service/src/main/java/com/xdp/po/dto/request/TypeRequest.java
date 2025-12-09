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
public class TypeRequest {
    private Long id;
    private String name;
    private String code;
    //thời gian chờ
    private Long duration;
    private Map<String, Object> locale;
    private String description;
    //loại giao dịch lấy từ MD
    private String transType;
    private String itemType;
    @Builder.Default
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;
}
