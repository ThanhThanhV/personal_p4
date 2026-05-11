package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.model.PrHeader;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BasePrHeader {

    private Long id;
    private String code;
    private String name;
    private String type;

    private String currency;
    private Double exchangeRate;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant exchangeEffectDate;

    private BigDecimal totalAmount;
    private BigDecimal baseAmount;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant requestDate;

    private String requester;
    private Long orgId;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant promiseDate;

    private String description;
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
