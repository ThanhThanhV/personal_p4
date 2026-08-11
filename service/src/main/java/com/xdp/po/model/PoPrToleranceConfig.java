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
 * đồng thời/hoặc mức chênh lệch tuyệt đối không vượt toleranceAmount (VNĐ) / item, tuỳ checkType:
 * PERCENT (chỉ check %), AMOUNT (chỉ check giá trị tuyệt đối), BOTH (check đồng thời cả 2 - AND).
 * 1 dòng config duy nhất / companyId.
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

    @Column(nullable = false, precision = 38, scale = 6)
    BigDecimal tolerancePercent;

    @Column(nullable = false, precision = 38, scale = 6)
    BigDecimal toleranceAmount;

    @Column(length = 500)
    String description;

    // PERCENT | AMOUNT | BOTH - xem CheckType
    @Column(length = 20, nullable = false)
    String checkType;

    public static PoPrToleranceConfig of(RequestContext context, BigDecimal tolerancePercent,
                                          BigDecimal toleranceAmount, String description, Integer status,
                                          String checkType) {
        Instant now = context.getRequestTime();
        return PoPrToleranceConfig.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .tolerancePercent(tolerancePercent)
                .toleranceAmount(toleranceAmount)
                .description(description)
                .checkType(checkType)
                .createDate(now)
                .modifiedDate(now)
                .status(status == null ? ApplicationConstants.ENTITY_ACTIVE : status)
                .build();
    }

    public void update(RequestContext context, BigDecimal tolerancePercent, BigDecimal toleranceAmount,
                        String description, Integer status, String checkType) {
        this.setTolerancePercent(tolerancePercent);
        this.setToleranceAmount(toleranceAmount);
        this.setDescription(description);
        this.setCheckType(checkType);
        this.setStatus(status == null ? ApplicationConstants.ENTITY_INACTIVE : status);
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }
}
