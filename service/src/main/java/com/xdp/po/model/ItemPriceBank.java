package com.xdp.po.model;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table(
        indexes = {
                @Index(name = "price_bank_item_unq", columnList = "companyId, itemId, supplier", unique = true),
                @Index(name = "price_bank_item_idx", columnList = "companyId, supplier")
        }
)
public class ItemPriceBank extends PersistableEntity<Long> {

    @Id
    // @IdSnowflake
    private Long id;

    // Item
    @Column(name = "item_id")
    private Long itemId;

    private String unit;

    // Giá
    @Column(precision = 38, scale = 6)
    private BigDecimal lastCost;
    @Column(precision = 38, scale = 6)
    private BigDecimal maxCost;
    @Column(precision = 38, scale = 6)
    private BigDecimal minCost;

    // Nhà cung cấp
    private String supplier;

    private Long poId;

    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    private Instant lastUpdate;

    private Long companyId;

    public static ItemPriceBank of(RequestContext context, Long poId,
                                   BigDecimal lastCost, BigDecimal maxCost, BigDecimal minCost,
                                   String supplier, Long itemId, String unit
    ) {
        Instant now = context.getRequestTime();

        return ItemPriceBank.builder()
                .id(SnowflakeId.getInstance().nextId())
                .lastUpdate(now)
                .itemId(itemId)
                .unit(unit)
                .supplier(supplier)
                .poId(poId)
                .lastCost(lastCost)
                .maxCost(maxCost)
                .minCost(minCost)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .createDate(now)
                .updateBy(context.getRequester())
                .modifiedDate(now)
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

}
