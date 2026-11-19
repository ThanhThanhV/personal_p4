package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.AmountTransactionDTO;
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

    // ID Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(name = "item_id", nullable = false)
    Long itemId;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site) || Tai san se khong can nha may
    @Column(name = "site_id")
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse) || Tai san se khong can kho
    @Column(name = "warehouse_id")
    Long warehouseId;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    Long orgId;

    // OrgCode lay ngam theo du lieu cua thang PR_Header
    String orgCode;

    // Ngay du kien nhan hang
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant promiseDate;

    // Don vi tinh
    @Column(nullable = false, length = 15)
    String unit;

    // So luong
    @Column(nullable = false, precision = 38, scale = 6)
    BigDecimal quantity;

    // So luong da dung tai thoi diem
    @Column(name = "used_qty_at_time", precision = 38, scale = 6)
    BigDecimal usedQtyAtTime;

    // So luong con lai tai thoi diem
    @Column(name = "remain_qty_at_time", precision = 38, scale = 6)
    BigDecimal remainQtyAtTime;

    // Don gia
    @Column(precision = 38, scale = 6)
    BigDecimal unitCost;

    // Phan tram chiet khau
    @Column(precision = 38, scale = 12)
    BigDecimal discountPercent;

    // So tien chiet khau
    @Column(precision = 38, scale = 6)
    BigDecimal discount;

    // Don gia sau cung (sau chiet khau)
    @Column(precision = 38, scale = 6)
    BigDecimal finalUnitCost;

    // Loai thue
    String taxType;

    // Ty gia thue
    @Column(precision = 38, scale = 6)
    BigDecimal taxRate;

    // Gia thue
    @Column(precision = 38, scale = 6)
    BigDecimal taxAmount;

    // Tong gia sau thue
    @Column(precision = 38, scale = 6)
    BigDecimal totalAmountAfterTax;

    // Thanh tien = unitCost * quantity
    @Column(precision = 38, scale = 6)
    BigDecimal totalAmount;

    @Column(columnDefinition = "text")
    String description;

    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String, Object> data;

    // flag hang KM
    Boolean isDiscountItem;

    public static PoTransaction clone(RequestContext context, PoHeader header, PoTransaction transaction) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(transaction.getUnitCost())
                .quantity(transaction.getQuantity())
                .discountPercent(transaction.getDiscountPercent())
                .discount(transaction.getDiscount())
                .finalUnitCost(transaction.getFinalUnitCost())
                .taxRate(transaction.getTaxRate())
                .build();

        Instant now = context.getRequestTime();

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
                .itemName(transaction.getItemName())
                .siteId(transaction.getSiteId())
                .warehouseId(transaction.getWarehouseId())
                .orgId(transaction.getOrgId())
                .orgCode(transaction.getOrgCode())
                .unit(transaction.getUnit())
                .quantity(transaction.getQuantity())
                .unitCost(transaction.getUnitCost())
                .discountPercent(amountTransactionDTO.getDiscountPercent())
                .discount(amountTransactionDTO.getDiscount())
                .finalUnitCost(amountTransactionDTO.getFinalUnitCost())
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
                .status(ApplicationConstants.STATUS_NEW)
                .isDiscountItem(transaction.getIsDiscountItem())
                .build();
    }

}
