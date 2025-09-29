package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PrItemSearch extends BasicSearch {

    Long ppHeaderId;

    @Builder.Default
    Long itemId = -1L;

    public Long getItemId() {
        return itemId == null ? -1L : itemId;
    }

}
