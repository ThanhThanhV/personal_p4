package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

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
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    @Column(nullable = false)
    Long itemId;

    @Column(length = 30)
    String itemCode;

    String itemName;

    String unit;

    String unitBase;

    Double unitCost;

    Double quantity;

    // Tong tien nguyen te
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount * exchangeRate
    BigDecimal baseAmount;

    // Ngay du kien nhan hang
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant promiseDate;

    @Column(columnDefinition = "text")
    String description;

    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String, Object> data;

    public BigDecimal getBaseAmount(Double rate) {
        if (baseAmount == null || rate == null || rate <= 0) {
            return BigDecimal.ZERO;
        }
        return baseAmount.multiply(BigDecimal.valueOf(rate));
    }

    /*public static PrTransaction create(RequestContext context, PrHeader prHeader, PrTransactionDTO dto) {
        return of(context, prHeader, dto);
    }*/

    /*public void update(RequestContext context, PrTransactionDTO dto, PrHeader prHeader) {
        Instant now = context.getRequestTime();

        this.setHeaderId(prHeader.getId());
        this.setHeaderCode(prHeader.getCode());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
        this.setItemName(dto.getItemName());
        this.setUnitBase(dto.getUnitBase());
        this.setUnit(dto.getUnit());
        this.setTotalAmount(dto.getTotalAmount());
        this.setBaseAmount(dto.getBaseAmount(prHeader.getExchangeRate()));
        this.setUnitCost(dto.getUnitCost());
        this.setQuantity(dto.getQuantity());
        this.setPromiseDate(dto.getPromiseDate());
        this.setDescription(dto.getDescription());
        this.setData(dto.getData());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }*/

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    /*private static PrTransaction of(RequestContext context, PrHeader prHeader, PrTransactionDTO dto) {
        Instant now = context.getRequestTime();
        Long id = SnowflakeId.getInstance().nextId();

        return PrTransaction.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .headerId(prHeader.getId())
                .headerCode(prHeader.getCode())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .unitBase(dto.getUnitBase())
                .unit(dto.getUnit())
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
                .baseAmount(dto.getBaseAmount(prHeader.getExchangeRate()))
                .quantity(dto.getQuantity())
                .promiseDate(Optional.ofNullable(dto.getPromiseDate()).orElse(now))
                .description(dto.getDescription())
                .data(dto.getData())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .build();
    }*/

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
                .itemCode(transaction.getItemCode())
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