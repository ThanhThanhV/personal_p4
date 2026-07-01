package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PrTransactionSearch extends BasicSearch {

    Long headerId;

    @Builder.Default
    String itemCode = DEFAULT_STRING;

    @Builder.Default
    String type = DEFAULT_STRING;

    Instant fromRequestDate;

    Instant toRequestDate;

    Instant fromPromiseDate;

    Instant toPromiseDate;

    public void setItemCode(String itemCode) {
        this.itemCode = itemCode == null ? "#" : itemCode;
    }

    public void setType(String type) {
        this.type = type == null ? "#" : type;
    }

}
