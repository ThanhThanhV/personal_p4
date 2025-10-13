package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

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

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Column(nullable = false)
    Long poHeaderId;

    // Ma yeu cau mua hang
    String prCode;

    // ID yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    Long prHeaderId;

    // ID chi tiet yeu cau mua hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.pr_transaction)
    Long prTransactionId;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(nullable = false)
    Long itemId;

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

    // So luong da nhan
    Double quantityReceived;

    // Don gia
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    @Column(columnDefinition = "text")
    String description;

    public static PoTransaction create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        return PoTransaction.builder()
                .id(SnowflakeId.getInstance().nextId())
                .poHeaderId(poHeaderId)
                .prCode(dto.getPrCode())
                .prHeaderId(dto.getPrHeaderId())
                .prTransactionId(dto.getPrTransactionId())
                .itemId(dto.getItemId())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .quantityReceived(dto.getQuantityReceived())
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

    public void update(RequestContext context, PoTransactionDTO dto) {
        this.setPrCode(dto.getPrCode());
        this.setPrHeaderId(dto.getPrHeaderId());
        this.setPrTransactionId(dto.getPrTransactionId());
        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setUnit(dto.getUnit());
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setTotalAmount(dto.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public static PoTransactionDTO toDTO(PoTransaction entity) {
        return MapperUtils.map(entity, new PoTransactionDTO());
    }

    public static List<PoTransactionDTO> toDTOs(List<PoTransaction> entities) {
        return entities.stream().map(PoTransaction::toDTO).collect(Collectors.toList());
    }

}