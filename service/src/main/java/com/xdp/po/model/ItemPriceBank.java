package com.xdp.po.model;


import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Entity
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        indexes = {
                @Index(name = "price_bank_item", columnList = "companyId, itemId"),
                @Index(name = "price_bank_item", columnList = "companyId, supplierId")
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
public class ItemPriceBank extends PersistableEntity<Long> {

    @Id
    Long id;
    //Item
    Long itemId;
    String itemCode;
    //Giá
    Double cost;
    //Nhà cung cấp
    Long supplierId;

    Long poId;

}
