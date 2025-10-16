package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.StringUtils;
import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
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
        name = "grn_transaction",
        indexes = {
                @Index(name = "grn_transaction_idx_status", columnList = "companyId, status"),
                @Index(name = "grn_transaction_idx_site_warehouse", columnList = "companyId, warehouseId, siteId"),
                @Index(name = "grn_transaction_idx_grn_header", columnList = "companyId, grnHeaderId, grnHeaderCode"),
                @Index(name = "grn_transaction_idx_po_header", columnList = "companyId, poHeaderId, poTransactionId"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Giao dich trong Phieu nhap kho tu PO (Goods Receipt Header)
public class GrnTransaction extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false, length = 50)
    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.grn_header)
    @Column(nullable = false)
    Long grnHeaderId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.grn_header)
    String grnHeaderCode;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Column(nullable = false)
    Long poHeaderId;

    // Ma don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    String poHeaderCode;

    // ID chi tiet giao dich don dat hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.po_transaction)
    @Column(nullable = false)
    Long poTransactionId;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(nullable = false)
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(length = 30)
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    @Column(nullable = false)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    @Column(nullable = false)
    Long warehouseId;

    // Don vi tinh
    @Column(nullable = false, length = 15)
    String unit;

    // So luong
    @Column(nullable = false)
    Double quantity;

    // Vi tri trong kho (Ke...)
    @Column(length = 30)
    String location;

    // Don gia
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    @Column(columnDefinition = "text")
    String description;

    public static GrnTransaction create(RequestContext context, GrnHeader grnHeader, GrnTransactionDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return GrnTransaction.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .grnHeaderId(grnHeader.getId())
                .grnHeaderCode(grnHeader.getCode())
                .poHeaderId(dto.getPoHeaderId())
                .poHeaderCode(dto.getPoHeaderCode())
                .poTransactionId(dto.getPoTransactionId())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .unit(dto.getUnit())
                .location(dto.getLocation())
                .quantity(dto.getQuantity())
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public static GrnTransaction create(RequestContext context, GrnHeader grnHeader, GrnTransactionDTO dto, PoTransaction poTransaction) {
        Long id = SnowflakeId.getInstance().nextId();
        return GrnTransaction.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .grnHeaderId(grnHeader.getId())
                .grnHeaderCode(grnHeader.getCode())
                .poHeaderId(dto.getPoHeaderId())
                .poHeaderCode(dto.getPoHeaderCode())
                .poTransactionId(Optional.ofNullable(dto.getPoTransactionId()).orElse(poTransaction.getId()))
                .itemId(Optional.ofNullable(dto.getItemId()).orElse(poTransaction.getItemId()))
                .itemName(Optional.ofNullable(dto.getItemName()).orElse(poTransaction.getItemName()))
                .siteId(Optional.ofNullable(dto.getSiteId()).orElse(poTransaction.getSiteId()))
                .warehouseId(Optional.ofNullable(dto.getWarehouseId()).orElse(poTransaction.getWarehouseId()))
                .unit(Optional.ofNullable(dto.getUnit()).orElse(poTransaction.getUnit()))
                .location(dto.getLocation())
                .quantity(Optional.ofNullable(dto.getQuantity()).orElse(poTransaction.getQuantity()))
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public static GrnTransactionDTO create(RequestContext context, PoTransactionDTO poTransactionDTO) {
        return GrnTransactionDTO.builder()
                .poHeaderId(poTransactionDTO.getPoHeaderId())
                .poTransactionId(poTransactionDTO.getId())
                .itemId(poTransactionDTO.getItemId())
                .itemName(poTransactionDTO.getItemName())
                .siteId(poTransactionDTO.getSiteId())
                .warehouseId(poTransactionDTO.getWarehouseId())
                .unit(poTransactionDTO.getUnit())
                .quantity(poTransactionDTO.getQuantity())
                .unitCost(poTransactionDTO.getUnitCost())
                .totalAmount(poTransactionDTO.getTotalAmount())
                .key(StringUtils.buildMultiKey(poTransactionDTO.getPoHeaderId(), poTransactionDTO.getId()))
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public void update(RequestContext context, GrnTransactionDTO dto) {
        this.setPoHeaderId(dto.getPoHeaderId());
        this.setPoTransactionId(dto.getPoTransactionId());
        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setUnit(dto.getUnit());
        this.setLocation(dto.getLocation());
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setTotalAmount(dto.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}