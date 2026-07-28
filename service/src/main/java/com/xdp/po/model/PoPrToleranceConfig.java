package com.xdp.po.model;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Khống chế PO vs PR (Kiểm soát kép): PO không vượt PR quá tolerancePercent (%) VỀ GIÁ TRỊ,
 * đồng thời mức chênh lệch tuyệt đối không vượt toleranceAmount (VNĐ) / item.
 * Cả 2 điều kiện chạy đồng thời (AND). 1 dòng config duy nhất / companyId.
 */
@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "po_pr_tolerance_config",
        indexes = {
                @Index(name = "po_pr_tolerance_config_unique", columnList = "companyId", unique = true)
        }
)
@EqualsAndHashCode(callSuper = false)
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PoPrToleranceConfig extends PersistableEntity<Long> {

    @Id
    Long id;

    @Column(nullable = false, precision = 9, scale = 4)
    BigDecimal tolerancePercent;

    @Column(nullable = false, precision = 18, scale = 2)
    BigDecimal toleranceAmount;

    @Column(length = 500)
    String description;

    public static PoPrToleranceConfig of(RequestContext context, BigDecimal tolerancePercent,
                                          BigDecimal toleranceAmount, String description, Integer status) {
        Instant now = context.getRequestTime();
        return PoPrToleranceConfig.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .tolerancePercent(tolerancePercent)
                .toleranceAmount(toleranceAmount)
                .description(description)
                .createDate(now)
                .modifiedDate(now)
                .status(status == null ? ApplicationConstants.ENTITY_ACTIVE : status)
                .build();
    }

    public void update(RequestContext context, BigDecimal tolerancePercent, BigDecimal toleranceAmount,
                        String description, Integer status) {
        this.setTolerancePercent(tolerancePercent);
        this.setToleranceAmount(toleranceAmount);
        this.setDescription(description);
        this.setStatus(status == null ? ApplicationConstants.ENTITY_INACTIVE : status);
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
