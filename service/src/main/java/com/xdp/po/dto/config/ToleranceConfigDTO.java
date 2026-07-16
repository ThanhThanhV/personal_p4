package com.xdp.po.dto.config;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Cấu hình dung sai giao nhận")
public class ToleranceConfigDTO {

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Tỷ lệ rate")
    BigDecimal rate;

    @Schema(description = "Số lượng max quantity")
    BigDecimal maxQuantity;

}
