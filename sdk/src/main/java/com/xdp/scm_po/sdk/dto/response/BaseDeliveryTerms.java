package com.xdp.scm_po.sdk.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.scm_po.sdk.dto.PurchasingCatalogEntry;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.io.Serializable;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Thông tin điều kiện giao hàng cơ sở")
public class BaseDeliveryTerms implements Serializable {

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Mã code")
    String code;

    @Schema(description = "Tên name")
    String name;

    @Schema(description = "Thông tin type")
    String type;

    @Schema(description = "Ngày hoặc thời điểm description")
    String description;

    @Schema(description = "Trạng thái status")
    Integer status;

    public static BaseDeliveryTerms of(PurchasingCatalogEntry deliveryTerms) {
        return BaseDeliveryTerms.builder()
                .id(deliveryTerms.getId())
                .code(deliveryTerms.getCode())
                .name(deliveryTerms.getName())
                .type(deliveryTerms.getType())
                .description(deliveryTerms.getDescription())
                .status(deliveryTerms.getStatus())
                .build();
    }
}
