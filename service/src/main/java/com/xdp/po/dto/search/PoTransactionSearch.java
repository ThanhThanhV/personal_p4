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

    @Builder.Default
    boolean remainingStock = false;

    public void setItemId(Long itemId) {
        this.itemId = itemId == null ? -1L : itemId;
    }

    public void setSiteId(Long siteId) {
        this.siteId = siteId == null ? -1L : siteId;
    }

    public void setWarehouseId(Long warehouseId) {
        this.warehouseId = warehouseId == null ? -1L : warehouseId;
    }

}
