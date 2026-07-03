package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PriceListTransactionSearch extends BasicSearch {

    Long headerId;

    @Builder.Default
    String itemCode = DEFAULT_STRING;

    public void setItemCode(String itemCode) {
        this.itemCode = itemCode == null ? "#" : itemCode;
    }

}
