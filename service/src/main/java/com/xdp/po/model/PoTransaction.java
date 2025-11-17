package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.AmountTransactionDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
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
                @Index(name = "po_transaction_idx_po_header", columnList = "companyId, poHeaderId"),
                @Index(name = "po_transaction_idx_pr_header", columnList = "companyId, prHeaderId, prTransactionId"),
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
    Long poHeaderId;

    // Ma yeu cau mua hang
    String prCode;

    // ID yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    Long prHeaderId;

    // ID chi tiet yeu cau mua hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.pr_transaction)
    Long prTransactionId;

    // Ma chi tiet yeu cau mua hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.pr_transaction)
    String prTransactionCode;

    // ID tham chieu Giao dich
    Long refId;

    // Ma tham chieu Giao dich
    String refCode;

    // Ma tham chieu cua Phieu
    String refHeaderCode;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(nullable = false)
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    @Column(nullable = false)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    @Column(nullable = false)
    Long warehouseId;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    Long orgId;

    // Don vi tinh
    @Column(nullable = false, length = 15)
    String unit;

    // So luong
    @Column(nullable = false)
    Double quantity;

    // So luong da nhan
    Double grQuantityReceived;

    // Don gia
    BigDecimal unitCost;

    // Loai thue
    String taxType;

    // Ty gia thue
    double taxRate;

    // Gia thue
    BigDecimal taxAmount;

    // Tong gia sau thue
    BigDecimal totalAmountAfterTax;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    @Column(columnDefinition = "text")
    String description;

    public static PoTransaction create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        Long id = SnowflakeId.getInstance().nextId();
        return PoTransaction.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .poHeaderId(poHeaderId)
                .prCode(dto.getPrCode())
                .prHeaderId(dto.getPrHeaderId())
                .prTransactionId(dto.getPrTransactionId())
                .prTransactionCode(dto.getPrTransactionCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .orgId(dto.getOrgId())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .grQuantityReceived(dto.getGrQuantityReceived())
                .unitCost(dto.getUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(dto.getTaxRate())
                .taxAmount(amountTransactionDTO.getTaxAmount())
                .totalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax())
                .totalAmount(amountTransactionDTO.getTotalAmount())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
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

        // this.setPrCode(dto.getPrCode());
        // this.setPrHeaderId(dto.getPrHeaderId());
        // this.setPrTransactionId(dto.getPrTransactionId());
        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
        this.setUnit(dto.getUnit());
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setTaxType(dto.getTaxType());
        this.setTaxRate(dto.getTaxRate());
        this.setTaxAmount(amountTransactionDTO.getTaxAmount());
        this.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        this.setTotalAmount(amountTransactionDTO.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}