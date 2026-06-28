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
                @Index(name = "quotation_detail_idx_item", columnList = "companyId, itemCode"),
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

    @Column(nullable = false, length = 30)
    String itemCode;


    // Don vi tinh
    String unit;

    BigDecimal quantity;

    BigDecimal unitCost;

    BigDecimal tax;

    BigDecimal discount;

    BigDecimal netPrice;

    BigDecimal totalAmount;

    String description;

}
