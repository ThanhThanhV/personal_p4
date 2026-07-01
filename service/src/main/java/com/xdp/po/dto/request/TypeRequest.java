package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TypeRequest {
    
    Long id;
    
    String name;
    
    String code;
    
    //thời gian chờ
    Long duration;
    
    Map<String, Object> locale;
    
    String description;
    
    //loại giao dịch lấy từ MD
    String transType;
    
    String itemType;
    
    @Builder.Default
    Integer status = ApplicationConstants.ENTITY_ACTIVE;
    
}
