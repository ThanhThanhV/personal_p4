package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "pr_transaction",
        indexes = {
                @Index(name = "pr_transaction_idx_code", columnList = "companyId, code"),
                @Index(name = "pr_transaction_idx_status", columnList = "companyId, status"),
                @Index(name = "pr_transaction_idx_item", columnList = "companyId, itemId"),
                @Index(name = "pr_transaction_idx_site_id", columnList = "companyId, siteId"),
                @Index(name = "pr_transaction_idx_warehouse_id", columnList = "companyId, warehouseId"),
                @Index(name = "pr_transaction_idx_header", columnList = "companyId, headerId, headerCode"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Giao dich trong Yeu cau mua hang (Purchase Requisition Transaction)
public class PrTransaction extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false, length = 50)
    String code;

    // ID yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    @Column(nullable = false)
    Long headerId;

    // Ma yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    @Column(length = 50)
    String headerCode;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    @Column(name = "site_id")
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    @Column(name = "warehouse_id")
    Long warehouseId;

    @Column(name = "item_id", nullable = false)
    Long itemId;

    String itemName;

    String unit;

    String unitBase;

    @Column(precision = 38, scale = 6)
    BigDecimal unitCost;

    @Column(precision = 38, scale = 6)
    BigDecimal quantity;

    // Tong tien nguyen te
    @Column(precision = 38, scale = 6)
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount * exchangeRate
    @Column(precision = 38, scale = 6)
    BigDecimal baseAmount;

    // Ngay du kien nhan hang
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant promiseDate;

    @Column(columnDefinition = "text")
    String description;

    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String, Object> data;

    public BigDecimal getBaseAmount(BigDecimal rate) {
        if (baseAmount == null
                || rate == null
                || rate.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }

        return baseAmount.multiply(rate);
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public static PrTransaction clone(RequestContext context, PrHeader header, PrTransaction transaction) {
        Instant now = context.getRequestTime();
        Long id = SnowflakeId.getInstance().nextId();
        String code = header.getCode() + ApplicationConstants.TransactionCode._PRT_.name() + id;
        return PrTransaction.builder()
                .id(id)
                .code(code)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .headerId(header.getId())
                .headerCode(header.getCode())
                .siteId(transaction.getSiteId())
                .warehouseId(transaction.getWarehouseId())
                .itemId(transaction.getItemId())
                .itemName(transaction.getItemName())
                .unitBase(transaction.getUnitBase())
                .unit(transaction.getUnit())
                .unitCost(transaction.getUnitCost())
                .totalAmount(transaction.getTotalAmount())
                .baseAmount(transaction.getBaseAmount(header.getExchangeRate()))
                .quantity(transaction.getQuantity())
                .promiseDate(now)
                .description(transaction.getDescription())
                .data(transaction.getData())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .build();
    }

}
