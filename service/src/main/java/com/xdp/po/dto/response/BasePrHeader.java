package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Thông tin yêu cầu mua hàng cơ sở")
public class BasePrHeader {

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Thông tin currency")
    String currency;

    @Schema(description = "ID exchange rate")
    BigDecimal exchangeRate;

    @Schema(description = "Ngày hoặc thời điểm exchange effect date")
    Instant exchangeEffectDate;

    @Schema(description = "Giá trị tiền total amount")
    BigDecimal totalAmount;

    @Schema(description = "Giá trị tiền base amount")
    BigDecimal baseAmount;

    @Schema(description = "Ngày hoặc thời điểm request date")
    Instant requestDate;

    @Schema(description = "ID requester")
    String requester;

    @Schema(description = "ID org id")
    Long orgId;

    @Schema(description = "Ngày hoặc thời điểm promise date")
    Instant promiseDate;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    @Schema(description = "Trạng thái status")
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
