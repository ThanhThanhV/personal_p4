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

    Long id;
    String code;
    String name;
    String type;

    String currency;
    BigDecimal exchangeRate;

    Instant exchangeEffectDate;

    BigDecimal totalAmount;
    BigDecimal baseAmount;

    Instant requestDate;

    String requester;
    Long orgId;

    Instant promiseDate;

    String description;
    Integer status;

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
