package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "quotation_detail",
        indexes = {
                @Index(name = "quotation_detail_idx_status", columnList = "companyId, status"),
                @Index(name = "quotation_detail_idx_item", columnList = "companyId, itemId"),
                @Index(name = "quotation_detail_idx_quotation_id", columnList = "companyId, quotationId"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bao gia chi tiet mua hang
public class QuotationDetail extends PersistableEntity<Long> {

    @Id
    Long id;

    Long quotationId;

    @Column(name = "item_id", nullable = false)
    Long itemId;

    // Don vi tinh
    String unit;

    @Column(precision = 38, scale = 6)
    BigDecimal quantity;

    @Column(precision = 38, scale = 6)
    BigDecimal unitCost;

    @Column(precision = 38, scale = 6)
    BigDecimal tax;

    @Column(precision = 38, scale = 6)
    BigDecimal discount;

    @Column(precision = 38, scale = 6)
    BigDecimal netPrice;

    @Column(precision = 38, scale = 6)
    BigDecimal totalAmount;

    String description;

}
