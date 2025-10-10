package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PrTransactionSearch extends BasicSearch {

    Long ppHeaderId;

    @Builder.Default
    Long itemId = -1L;

    public void setItemId(Long itemId) {
        this.itemId = itemId == null ? -1L : itemId;
    }

}
