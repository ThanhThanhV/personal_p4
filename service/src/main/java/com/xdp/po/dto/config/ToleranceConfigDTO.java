package com.xdp.po.dto.config;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ToleranceConfigDTO {

    String type;

    BigDecimal rate;

    BigDecimal maxQuantity;

}