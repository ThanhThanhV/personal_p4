package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Yêu cầu theo loại nghiệp vụ")
public class TypeRequest {
    
    @Schema(description = "ID id")
    Long id;
    
    @Schema(description = "Tên name")
    String name;
    
    @Schema(description = "Mã code")
    String code;
    
    //thời gian chờ
    @Schema(description = "ID duration")
    Long duration;
    
    @Schema(description = "Thông tin locale")
    Map<String, Object> locale;
    
    @Schema(description = "Ngày hoặc thời điểm description")
    String description;
    
    //loại giao dịch lấy từ MD
    @Schema(description = "Thông tin trans type")
    String transType;
    
    @Schema(description = "ID item type")
    String itemType;
    
    @Builder.Default
    @Schema(description = "Trạng thái status")
    Integer status = ApplicationConstants.ENTITY_ACTIVE;
    
}
