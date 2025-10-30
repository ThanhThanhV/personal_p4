package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.model.PrHeader;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Date;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BasePrHeader {
    private Long id;
    private String code;
    private String name;
    private String type;

    private String currency;
    private Double exchangeRate;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssZ", timezone = "Asia/Ho_Chi_Minh")
    private Date exchangeEffectDate;

    private BigDecimal totalAmount;
    private BigDecimal baseAmount;
    private Date requestDate;
    private String requester;
    private Long orgId;
    private Date promiseDate;

    private Map<String, Object> description;
    private Integer status;

    public static BasePrHeader of(PrHeader entity) {
        return BasePrHeader.builder()
                .id(entity.getId())
                .code(entity.getCode())
                .name(entity.getName())
                .type(entity.getType())
                .currency(entity.getCurrency())
                .exchangeRate(entity.getExchangeRate())
                .exchangeEffectDate(entity.getExchangeEffectDate())
                .totalAmount(entity.getTotalAmount())
                .baseAmount(entity.getBaseAmount())
                .requestDate(entity.getRequestDate())
                .requester(entity.getRequester())
                .orgId(entity.getOrgId())
                .promiseDate(entity.getPromiseDate())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .build();
    }

}
