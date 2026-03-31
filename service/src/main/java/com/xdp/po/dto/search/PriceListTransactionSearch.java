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
    Long itemId = -1L;

    public void setItemId(Long itemId) {
        this.itemId = itemId == null ? -1L : itemId;
    }

}
