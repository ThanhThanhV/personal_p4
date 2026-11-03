package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.converter.HashMapConverter;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.AmountTransactionDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Dòng GR lưu tại PO; cấu hình HSD của Item vẫn thuộc Inventory.
 *
 * <p>Chỉ lưu NSX/HSD thực tế ở hai cột ngày, snapshot trong data.expiryPolicy.
 * Ngày nullable để hỗ trợ hàng không quản lý HSD và GR đồng bộ thủ công chưa đủ ngày;
 * điều kiện bắt buộc được kiểm tra theo syncAuto và cấu hình ở GrReceiptExpiryService.</p>
 */
@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "gr_transaction",
        indexes = {
                @Index(name = "gr_transaction_idx_code", columnList = "companyId, code"),
                @Index(name = "gr_transaction_idx_status", columnList = "companyId, status"),
                @Index(name = "gr_transaction_idx_site_warehouse", columnList = "companyId, warehouseId, siteId"),
                @Index(name = "gr_transaction_idx_header", columnList = "companyId, headerId, headerCode"),
                @Index(name = "gr_transaction_idx_ref_id", columnList = "companyId, refId"),
                @Index(name = "gr_transaction_idx_ref_code", columnList = "companyId, refCode"),
                @Index(name = "gr_transaction_idx_ref_header_code", columnList = "companyId, refHeaderCode"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = AccessLevel.PRIVATE)
public class GrTransaction extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false, length = 50)
    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    @Column(nullable = false)
    Long headerId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    @Column(length = 50)
    String headerCode;

    // ID tham chieu Giao dich
    Long refId;

    // Ma tham chieu Giao dich
    String refCode;

    // Ma tham chieu cua Phieu
    String refHeaderCode;

    // flag hàng KM
    Boolean isDiscountItem;

    // ID Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    @Column(name = "item_id", nullable = false)
    Long itemId;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    @Column(name = "site_id")
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    @Column(name = "warehouse_id")
    Long warehouseId;

    // Don vi phong ban
    Long orgId;

    // Don vi tinh
    @Column(nullable = false, length = 15)
    String unit;

    // Ngày sản xuất thực tế, đồng bộ nguyên giá trị sang Inventory sau validation.
    @Column(name = "manufactured_at")
    Instant manufacturedAt;

    // Mốc hết hạn loại trừ: 00:00 ngày kế tiếp sau HSD theo Asia/Ho_Chi_Minh.
    @Column(name = "expired_at")
    Instant expiredAt;

    // So luong
    @Column(nullable = false, precision = 38, scale = 6)
    BigDecimal quantity;

    // So luong da dung tai thoi diem
    @Column(name = "used_qty_at_time", precision = 38, scale = 6)
    BigDecimal usedQtyAtTime;

    // So luong con lai tai thoi diem
    @Column(name = "remain_qty_at_time", precision = 38, scale = 6)
    BigDecimal remainQtyAtTime;

    // Vi tri trong kho (Ke...)
    @Column(length = 30)
    String location;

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

    // Metadata gồm expiryPolicy; cập nhật phải gộp để giữ các khóa của chức năng khác.
    @Column(columnDefinition = "text")
    @Convert(converter = HashMapConverter.class)
    Map<String, Object> data;

    public static GrTransaction create(RequestContext context, GrHeader grHeader, GrTransactionDTO dto) {
        Instant now = context.getRequestTime();

        Long id = SnowflakeId.getInstance().nextId();

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(Optional.ofNullable(dto.getUnitCost()).orElse(BigDecimal.ZERO))
                .quantity(Optional.ofNullable(dto.getQuantity()).orElse(BigDecimal.ZERO))
                .discountPercent(dto.getDiscountPercent())
                .discount(dto.getDiscount())
                .finalUnitCost(dto.getFinalUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(Optional.ofNullable(dto.getTaxRate()).orElse(BigDecimal.ZERO))
                .build();

        return GrTransaction.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .headerId(grHeader.getId())
                .headerCode(grHeader.getCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemId(dto.getItemId())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .orgId(dto.getOrgId())
                .unit(dto.getUnit())
                .location(dto.getLocation())
                // Ngày/snapshot đã được service kiểm tra theo syncAuto và cấu hình Item.
                .manufacturedAt(dto.getManufacturedAt())
                .expiredAt(dto.getExpiredAt())
                .data(dto.getData())
                .quantity(dto.getQuantity())
                .unitCost(dto.getUnitCost())
                .discountPercent(amountTransactionDTO.getDiscountPercent())
                .discount(amountTransactionDTO.getDiscount())
                .finalUnitCost(amountTransactionDTO.getFinalUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(dto.getTaxRate())
                .taxAmount(amountTransactionDTO.getTaxAmount())
                .totalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax())
                .totalAmount(amountTransactionDTO.getTotalAmount())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createDate(now)
                .modifiedDate(now)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .isDiscountItem(dto.getIsDiscountItem() != null ? dto.getIsDiscountItem() : false)
                .build();
    }

    public void update(RequestContext context, GrTransactionDTO dto) {
        Instant now = context.getRequestTime();

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(Optional.ofNullable(dto.getUnitCost()).orElse(BigDecimal.ZERO))
                .quantity(Optional.ofNullable(dto.getQuantity()).orElse(BigDecimal.ZERO))
                .discountPercent(dto.getDiscountPercent())
                .discount(dto.getDiscount())
                .finalUnitCost(dto.getFinalUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(Optional.ofNullable(dto.getTaxRate()).orElse(BigDecimal.ZERO))
                .build();

        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
        this.setUnit(dto.getUnit());
        this.setLocation(dto.getLocation());
        this.setManufacturedAt(dto.getManufacturedAt());
        this.setExpiredAt(dto.getExpiredAt());
        // Gộp metadata để cập nhật HSD không xóa dữ liệu của các chức năng khác.
        this.setData(MapUtils.mergeData(this.data, dto.getData()));
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setDiscountPercent(amountTransactionDTO.getDiscountPercent());
        this.setDiscount(amountTransactionDTO.getDiscount());
        this.setFinalUnitCost(amountTransactionDTO.getFinalUnitCost());
        this.setTaxType(dto.getTaxType());
        this.setTaxRate(dto.getTaxRate());
        this.setTaxAmount(amountTransactionDTO.getTaxAmount());
        this.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        this.setTotalAmount(amountTransactionDTO.getTotalAmount());
        this.setDescription(dto.getDescription());
        this.setIsDiscountItem(dto.getIsDiscountItem() != null ? dto.getIsDiscountItem() : false);

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

}
