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
public class PoTransactionSearch extends BasicSearch {

    Long poHeaderId;

    String itemType;

    @Builder.Default
    String itemCode = DEFAULT_STRING;

    @Builder.Default
    String siteCode = DEFAULT_STRING;

    @Builder.Default
    String warehouseCode = DEFAULT_STRING;

    public void setItemCode(String itemCode) {
        this.itemCode = itemCode == null ? "#" : itemCode;
    }

    public void setSiteCode(String siteCode) {
        this.siteCode = siteCode == null ? "#" : siteCode;
    }

    public void setWarehouseCode(String warehouseCode) {
        this.warehouseCode = warehouseCode == null ? "#" : warehouseCode;
    }

}
