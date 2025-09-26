package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PrHeaderRequest {
    private Long id;
    private String code;
    private String name;
    private String type;
    
    private String currency;
    private Double exchangeRate;
    private Double exchangeType;

    private String referType;
    private String referNo;
    
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    private Date exchangeEffectDate;
    
    private Double totalAmount;
    private Double baseAmount;
    private Date requestDate;
    private String requester;
    private Long orgId;
    private Date promiseDate;
    
    private Map<String, Object> description;
    
    @Builder.Default
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;
}
