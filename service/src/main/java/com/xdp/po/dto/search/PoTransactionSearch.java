package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
public class PoTransactionSearch extends BasicSearch {

    Long poHeaderId;

    @Builder.Default
    Long itemId = -1L;

    @Builder.Default
    Long siteId = -1L;

    @Builder.Default
    Long warehouseId = -1L;

    public Long getItemId() {
        return itemId == null ? -1L : itemId;
    }

    public Long getSiteId() {
        return siteId == null ? -1L : siteId;
    }

    public Long getWarehouseId() {
        return warehouseId == null ? -1L : warehouseId;
    }

}
