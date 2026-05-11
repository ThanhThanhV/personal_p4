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

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    // @Column(nullable = false)
    // Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    // @Column(nullable = false)
    // Long warehouseId;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(nullable = false)
    Long itemId;

    @Column(length = 30)
    String itemCode;

    String itemName;

    String unit;

    String unitBase;

    // Don gia
    Double unitCost;

    @Column(columnDefinition = "TEXT")
    String description;

    public static PriceListTransaction create(RequestContext context, PriceListHeader header, PrTransactionDTO dto) {
        return of(context, header, dto);
    }

    public void update(RequestContext context, PrTransactionDTO dto, PriceListHeader header) {
        Instant now = context.getRequestTime().toInstant();

        // this.setSiteId(dto.getSiteId());
        // this.setWarehouseId(dto.getWarehouseId());
        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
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
        Instant now = context.getRequestTime().toInstant();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    private static PriceListTransaction of(RequestContext context, PriceListHeader header, PrTransactionDTO dto) {
        Instant now = context.getRequestTime().toInstant();
        Long id = SnowflakeId.getInstance().nextId();
        return PriceListTransaction.builder()
                .id(id)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .headerId(header.getId())
                .headerCode(header.getCode())
                //.siteId(dto.getSiteId())
                //.warehouseId(dto.getWarehouseId())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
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