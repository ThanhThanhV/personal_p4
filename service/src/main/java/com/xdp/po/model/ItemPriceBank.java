package com.xdp.po.model;


import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.BaseEntity;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.math.BigDecimal;
import java.util.Date;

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
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;

    // Item
    private Long itemId;
    private String unit;

    // Giá
    private BigDecimal lastCost;
    private BigDecimal maxCost;
    private BigDecimal minCost;

    // Nhà cung cấp
    private String supplier;

    private Long poId;
    private Date lastUpdate;
    private Long companyId;

    public static ItemPriceBank of(RequestContext context, Long poId,
                                   BigDecimal lastCost, BigDecimal maxCost, BigDecimal minCost,
                                   String supplier, Long itemId, String unit
    ) {
        return ItemPriceBank.builder()
                .lastUpdate(context.getRequestTime())
                .itemId(itemId)
                .unit(unit)
                .supplier(supplier)
                .poId(poId)
                .lastCost(lastCost)
                .maxCost(maxCost)
                .minCost(minCost)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .createDate(context.getRequestTime())
                .updateBy(context.getRequester())
                .modifiedDate(context.getRequestTime())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

}
