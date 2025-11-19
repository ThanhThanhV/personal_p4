package com.xdp.po.model;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.BaseEntity;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.GenericGenerator;

import java.util.Date;

@Entity
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        indexes = {
                @Index(name = "price_bank_item_unq", columnList = "companyId, itemId, supplierId", unique = true),
                @Index(name = "price_bank_item_idx", columnList = "companyId, supplierId")
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
public class ItemPriceBank extends BaseEntity<Long> {

    @Id
    @GenericGenerator(name = "id", strategy = "com.xdp.lib.generator.SnowflakeId")
    @GeneratedValue(generator = "id")
    private Long id;
    //Item
    private Long itemId;
    //Giá
    private Double cost;
    //Nhà cung cấp
    private String supplier;

    private Long poId;
    private Date lastUpdate;
    private Long companyId;


    public static ItemPriceBank of(Long companyId, Long itemId, Double cost, String supplier, Long poId) {
        return ItemPriceBank.builder()
                .companyId(companyId)
                .lastUpdate(new Date())
                .itemId(itemId)
                .cost(cost)
                .supplier(supplier)
                .poId(poId)
                .build();
    }

}
