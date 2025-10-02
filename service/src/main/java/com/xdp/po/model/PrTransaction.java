package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Map;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "pr_transaction_idx", columnList = "companyId, prHeaderId"),
})
@SuperBuilder
@IdClass(Identity.class)
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrTransaction extends PersistableEntity<Long> {

    @Id
    Long id;
    Long prHeaderId;
    Long itemId;
    String itemName;

    String unitRequest;
    String unitBase;

    Double unitCost;
    Double quantity;

    // Tong tien nguyen te
    Double totalAmount;

    // Tong tien ban te = totalAmount * exchangeRate
    Double baseAmount;

    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String, Object> description;

}