package com.xdp.po.model;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@Entity
@Table(name = "ref_usage",
        indexes = {
                // @Index(name = "ref_usage_unique", columnList = "companyId, sourceType, sourceCode, sourceTransId, targetType, targetCode, targetTransId", unique = true),
                @Index(name = "ref_usage_idx_source", columnList = "companyId, sourceType, sourceCode, sourceTransId"),
                @Index(name = "ref_usage_idx_target", columnList = "companyId, targetType, targetCode, targetTransId"),
                @Index(name = "ref_usage_idx_source_target", columnList = "companyId, sourceType, sourceCode, sourceTransId, targetType, targetCode, targetTransId"),
                @Index(name = "ref_usage_idx_target_source", columnList = "companyId, targetType, targetCode, targetTransId, sourceType, sourceCode, sourceTransId"),
                @Index(name = "ref_usage_idx_create_date", columnList = "companyId, createDate")
        })
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bang tham chieu so luong giua cac loai
public class RefUsage extends PersistableEntity<Long> {

    @Id
    Long id;

    // Loai Nguon tham chieu PR
    @Column(name = "source_type", nullable = false, length = 50)
    String sourceType;

    // Ma header cua giao dich Nguon
    @Column(name = "source_code", nullable = false)
    String sourceCode;

    // ID cua giao dich Nguon
    @Column(name = "source_trans_id", nullable = false)
    Long sourceTransId;

    // Loai Dich tham chieu PO
    @Column(name = "target_type", nullable = false, length = 50)
    String targetType;

    // ID cua giao dich Dich
    @Column(name = "target_code", nullable = false)
    String targetCode;

    // ID cua giao dich Dich
    @Column(name = "target_trans_id", nullable = false)
    Long targetTransId;

    @Column(name = "quantity", nullable = false, precision = 38, scale = 6)
    BigDecimal quantity;

    // Don vi hien tai
    @Column(name = "unit", length = 50, nullable = false)
    String unit;

    // So luong co so da quy doi
    @Column(name = "base_quantity", nullable = false, precision = 38, scale = 6)
    BigDecimal baseQuantity;

    // Don vi co so
    @Column(name = "base_unit", length = 50, nullable = false)
    String baseUnit;

    // flag Hàng KM
    Boolean isDiscountItem;

    @PostPersist
    void markPersisted() {
        markNotNew();
    }

    public static RefUsage of(RequestContext context, RefUsagePoDTO dto) {
        Instant now = context.getRequestTime();

        return RefUsage.builder()
                .id(SnowflakeId.getInstance().nextId())
                // Source
                .sourceType(dto.getSourceType())
                .sourceCode(dto.getSourceCode())
                .sourceTransId(dto.getSourceTransId())
                // Target
                .targetType(dto.getTargetType())
                .targetCode(dto.getTargetCode())
                .targetTransId(dto.getTargetTransId())
                // Quantity
                .quantity(dto.getQuantity())
                .baseQuantity(dto.getBaseQuantity())
                // Unit
                .unit(dto.getUnit())
                .baseUnit(dto.getBaseUnit())
                // Info Audit
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .isNew(true)
                .isDiscountItem(false)
                .build();
    }

    public void update(RequestContext context, RefUsagePoDTO dto) {
        Instant now = context.getRequestTime();

        this.setQuantity(dto.getQuantity());
        this.setBaseQuantity(dto.getBaseQuantity());
        this.setUnit(dto.getUnit());
        this.setBaseUnit(dto.getBaseUnit());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public String buildUsageKey() {
        return String.join(
                "#",
                this.sourceType,
                this.sourceCode,
                String.valueOf(this.sourceTransId),
                this.targetType,
                this.targetCode,
                String.valueOf(this.targetTransId)
        );
    }

}
