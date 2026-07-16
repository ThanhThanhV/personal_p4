package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Yêu cầu xử lý giao dịch cơ sở")
public class BaseTransactionRequest {

    // Loai: HEADER/TRANSACTION
    @Schema(description = "Thông tin type")
    String type;

    // ID cua HEADER/TRANSACTION
    @Schema(description = "ID id")
    Long id;

}
