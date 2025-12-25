package com.xdp.po.dto;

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
public class ViewHeaderItemDTO {

    Long headerId;

    Long transactionId;

    Long itemId;

    String itemCode;

    public ViewHeaderItemDTO(Long headerId, Long transactionId, Long itemId, String itemCode) {
        this.headerId = headerId;
        this.transactionId = transactionId;
        this.itemId = itemId;
        this.itemCode = itemCode;
    }

}
