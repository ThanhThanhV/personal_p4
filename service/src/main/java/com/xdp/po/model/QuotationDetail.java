package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "QuotationDetailIndex", columnList = "companyId,quotationId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class QuotationDetail extends PersistableEntity<Long> {
    @Id
    private Long id;
    private Long quotationId;
    private Long itemId;
    private String itemCode;
    private Long quotedQuantity;
    //Đơn vị tính
    private String unit;
    private BigDecimal unitPrice;
    private BigDecimal tax;
    private BigDecimal discount;
    private BigDecimal netPrice;
    private String description;

}
