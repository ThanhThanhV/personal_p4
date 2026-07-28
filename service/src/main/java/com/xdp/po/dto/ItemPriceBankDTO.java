package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ItemPriceBankDTO {

    @Schema(description = "ID mặt hàng/vật tư", example = "3001")
    Long itemId;

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    String itemCode;

    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal unitCost;

    @Schema(description = "Thông tin unit")
    String unit;

    @Schema(description = "ID id")
    Long id;

    @Schema(description = "Giá trị tiền last cost")
    BigDecimal lastCost;

    @Schema(description = "ID max cost")
    BigDecimal maxCost;

    @Schema(description = "Giá trị tiền min cost")
    BigDecimal minCost;

    @Schema(description = "Thông tin supplier")
    String supplier;

    @Schema(description = "ID po id")
    Long poId;

    @Schema(description = "Ngày hoặc thời điểm last update")
    Instant lastUpdate;

    @Schema(description = "Tên mặt hàng/vật tư", example = "Bánh kẹo Kombucha")
    String itemName;

    @Schema(description = "Tên nhà cung cấp", example = "Công ty TNHH Vận Tải")
    String supplierName;

    public static ItemPriceBankDTO from(com.xdp.po.model.ItemPriceBank entity, String itemCode) {
        return from(entity, itemCode, null, null);
    }

    public static ItemPriceBankDTO from(com.xdp.po.model.ItemPriceBank entity, String itemCode, String itemName, String supplierName) {
        if (entity == null) return null;
        return ItemPriceBankDTO.builder()
                .id(entity.getId())
                .itemId(entity.getItemId())
                .itemCode(itemCode)
                .itemName(itemName)
                .unit(entity.getUnit())
                .lastCost(entity.getLastCost())
                .maxCost(entity.getMaxCost())
                .minCost(entity.getMinCost())
                .supplier(entity.getSupplier())
                .supplierName(supplierName)
                .poId(entity.getPoId())
                .lastUpdate(entity.getLastUpdate())
                .build();
    }

}
