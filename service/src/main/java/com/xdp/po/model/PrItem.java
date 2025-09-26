package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrItemRequest;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;


@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "po_group_idx", columnList = "companyId, prId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class PrItem extends PersistableEntity<Long> {
    @Id
    private Long id;
    private Long prId;
    private Long itemId;
    private String itemName;

    private String unitRequest;
    private String unitBase;

    private Double unitCost;
    private Double quantity;

    //Tổng tiền nguyên tệ
    private Double totalAmount;
    //tổng tiền bản tệ = totalAmount  * exchangeRate
    private Double baseAmount;

    private String description;
    
}