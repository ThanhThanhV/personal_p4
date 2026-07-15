package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Liên kết chứng từ, giao dịch và mặt hàng")
public class ViewHeaderItemDTO {

    @Schema(description = "ID header id")
    Long headerId;

    @Schema(description = "ID transaction id")
    Long transactionId;

    @Schema(description = "ID item id")
    Long itemId;

    @Schema(description = "Mã item code")
    String itemCode;

    public ViewHeaderItemDTO(Long headerId, Long transactionId, String itemCode) {
        this.headerId = headerId;
        this.transactionId = transactionId;
        this.itemCode = itemCode;
    }

    public ViewHeaderItemDTO(Long headerId, Long transactionId, Long itemId) {
        this.headerId = headerId;
        this.transactionId = transactionId;
        this.itemId = itemId;
    }

}
