package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PrTransactionDTO;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "price_list_transaction",
        indexes = {
                @Index(name = "price_list_transaction_idx_status", columnList = "companyId, status"),
                @Index(name = "price_list_transaction_idx_item", columnList = "companyId, itemId"),
                // @Index(name = "price_list_transaction_idx_site", columnList = "companyId, siteId"),
                // @Index(name = "price_list_transaction_idx_warehouse", columnList = "companyId, warehouseId"),
                @Index(name = "price_list_transaction_idx_header", columnList = "companyId, headerId, headerCode"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Giao dich trong Bang gia
public class PriceListTransaction extends PersistableEntity<Long> {

    @Id
    Long id;

    // ID Bang gia (Lay tu Bang gia trong {h-schema}price_list_header)
    @Column(nullable = false)
    Long headerId;

    // Ma Bang gia (Lay tu Bang gia trong {h-schema}price_list_header)
    String headerCode;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(name = "item_id", nullable = false)
    Long itemId;

    String itemName;

    String unit;

    String unitBase;

    // Don gia
    @Column(precision = 38, scale = 6)
    BigDecimal unitCost;

    @Column(columnDefinition = "TEXT")
    String description;

    public static PriceListTransaction create(RequestContext context, PriceListHeader header, PrTransactionDTO dto) {
        return of(context, header, dto);
    }

    public void update(RequestContext context, PrTransactionDTO dto, PriceListHeader header) {
        Instant now = context.getRequestTime();

        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setUnit(dto.getUnit());
        this.setUnitBase(dto.getUnitBase());
        this.setUnitCost(dto.getUnitCost());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    private static PriceListTransaction of(RequestContext context, PriceListHeader header, PrTransactionDTO dto) {
        Instant now = context.getRequestTime();
        Long id = SnowflakeId.getInstance().nextId();
        return PriceListTransaction.builder()
                .id(id)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .headerId(header.getId())
                .headerCode(header.getCode())
                .itemId(dto.getItemId())
                .itemName(dto.getItemName())
                .unit(dto.getUnit())
                .unitBase(dto.getUnitBase())
                .unitCost(dto.getUnitCost())
                .description(dto.getDescription())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .build();
    }

}
