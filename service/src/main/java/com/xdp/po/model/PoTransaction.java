package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.AmountTransactionDTO;
import com.xdp.po.dto.PoTransactionDTO;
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
        name = "po_transaction",
        indexes = {
                @Index(name = "po_transaction_idx_status", columnList = "companyId, status"),
                @Index(name = "po_transaction_idx_site_warehouse", columnList = "companyId, warehouseId, siteId"),
                @Index(name = "po_transaction_idx_header", columnList = "companyId, headerId, headerCode"),
                @Index(name = "po_transaction_idx_org", columnList = "companyId, orgId, orgCode"),
                @Index(name = "po_transaction_idx_ref_id", columnList = "companyId, refId"),
                @Index(name = "po_transaction_idx_ref_code", columnList = "companyId, refCode"),
                @Index(name = "po_transaction_idx_ref_header_code", columnList = "companyId, refHeaderCode"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong don dat hang
public class PoTransaction extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false, length = 50)
    String code;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Column(nullable = false)
    Long headerId;

    // Ma don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Column(length = 50)
    String headerCode;

    // ID tham chieu Giao dich
    Long refId;

    // Ma tham chieu Giao dich
    String refCode;

    // Ma tham chieu cua Phieu PR
    String refHeaderCode;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(nullable = false)
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(length = 30)
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site) || Tai san se khong can nha may
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse) || Tai san se khong can kho
    Long warehouseId;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    Long orgId;

    // OrgCode lay ngam theo du lieu cua thang PR_Header
    String orgCode;

    // Ngay du kien nhan hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant promiseDate;

    // Don vi tinh
    @Column(nullable = false, length = 15)
    String unit;

    // So luong
    @Column(nullable = false)
    Double quantity;

    // So luong da dung tai thoi diem
    @Column(name = "used_qty_at_time")
    Double usedQtyAtTime;

    // So luong con lai tai thoi diem
    @Column(name = "remain_qty_at_time")
    Double remainQtyAtTime;

    // Don gia
    BigDecimal unitCost;

    // Loai thue
    String taxType;

    // Ty gia thue
    Double taxRate;

    // Gia thue
    BigDecimal taxAmount;

    // Tong gia sau thue
    BigDecimal totalAmountAfterTax;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    @Column(columnDefinition = "text")
    String description;

    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String, Object> data;

    public static PoTransaction clone(RequestContext context, PoHeader header, PoTransaction transaction) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(transaction.getUnitCost())
                .quantity(BigDecimal.valueOf(transaction.getQuantity()))
                .taxRate(BigDecimal.valueOf(transaction.getTaxRate()))
                .build();

        Instant now = context.getRequestTime().toInstant();

        Long id = SnowflakeId.getInstance().nextId();
        return PoTransaction.builder()
                .id(id)
                .code(header.getCode() + ApplicationConstants.TransactionCode._POT_.name() + id)
                .headerId(header.getId())
                .headerCode(header.getCode())
                .refId(transaction.getRefId())
                .refCode(transaction.getRefCode())
                .refHeaderCode(transaction.getRefHeaderCode())
                .itemId(transaction.getItemId())
                .itemCode(transaction.getItemCode())
                .itemName(transaction.getItemName())
                .siteId(transaction.getSiteId())
                .warehouseId(transaction.getWarehouseId())
                .orgId(transaction.getOrgId())
                .orgCode(transaction.getOrgCode())
                .unit(transaction.getUnit())
                .quantity(transaction.getQuantity())
                .unitCost(transaction.getUnitCost())
                .taxType(transaction.getTaxType())
                .taxRate(transaction.getTaxRate())
                .taxAmount(amountTransactionDTO.getTaxAmount())
                .totalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax())
                .totalAmount(amountTransactionDTO.getTotalAmount())
                .description(transaction.getDescription())
                .data(transaction.getData())
                .companyId(context.getCompanyId())
                .createDate(now)
                .modifiedDate(now)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public static PoTransaction create(RequestContext context, PoHeader poHeader, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        Instant now = context.getRequestTime().toInstant();

        Long id = SnowflakeId.getInstance().nextId();
        return PoTransaction.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .headerId(poHeader.getId())
                .headerCode(poHeader.getCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .orgId(dto.getOrgId())
                .orgCode(dto.getOrgCode())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .unitCost(dto.getUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(dto.getTaxRate())
                .taxAmount(amountTransactionDTO.getTaxAmount())
                .totalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax())
                .totalAmount(amountTransactionDTO.getTotalAmount())
                .description(dto.getDescription())
                .data(dto.getData())
                .companyId(context.getCompanyId())
                .createDate(now)
                .modifiedDate(now)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public void update(RequestContext context, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        Instant now = context.getRequestTime().toInstant();

        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
        this.setOrgCode(dto.getOrgCode());
        this.setUnit(dto.getUnit());
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setTaxType(dto.getTaxType());
        this.setTaxRate(dto.getTaxRate());
        this.setTaxAmount(amountTransactionDTO.getTaxAmount());
        this.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        this.setTotalAmount(amountTransactionDTO.getTotalAmount());
        this.setDescription(dto.getDescription());
        this.setData(dto.getData());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

}