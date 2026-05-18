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
    Long itemId = DEFAULT_LONG;

    @Builder.Default
    String type = DEFAULT_STRING;

    Instant fromRequestDate;

    Instant toRequestDate;

    Instant fromPromiseDate;

    Instant toPromiseDate;

    public void setItemId(Long itemId) {
        this.itemId = itemId == null ? -1L : itemId;
    }

    public void setType(String type) {
        this.type = type == null ? "#" : type;
    }

}
