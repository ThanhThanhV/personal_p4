package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Map;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "po_item",
        indexes = {
                @Index(name = "po_item_idx_status", columnList = "companyId, status"),
                @Index(name = "po_item_idx_site_warehouse", columnList = "companyId, warehouseId, siteId"),
                @Index(name = "po_item_idx_po_header", columnList = "companyId, poHeaderId"),
                @Index(name = "po_item_idx_pr_header", columnList = "companyId, prHeaderId, prItemId"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong don dat hang
public class PoItem extends PersistableEntity<Long> {

    @Id
    Long id;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    @Column(nullable = false)
    Long poHeaderId;

    // ID yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    Long prHeaderId;

    // ID chi tiet yeu cau mua hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.pr_item)
    Long prItemId;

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

    // Don gia
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;
    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String,Object> description;

}