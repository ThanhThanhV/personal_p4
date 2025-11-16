package com.xdp.po.model;

import com.xdp.lib.models.PersistableEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Setter
@Getter
@Entity
@Table(name = "ref_usage",
        indexes = {
                @Index(name = "ref_usage_unique", columnList = "companyId, sourceType, sourceCode, sourceTransId, targetType, targetCode, targetTransId", unique = true),
                @Index(name = "ref_usage_idx_source", columnList = "companyId, sourceType, sourceCode, sourceTransId"),
                @Index(name = "ref_usage_idx_target", columnList = "companyId, targetType, targetCode, targetTransId"),
                @Index(name = "ref_usage_idx_source_target", columnList = "companyId, sourceType, sourceCode, sourceTransId, targetType, targetCode, targetTransId"),
                @Index(name = "ref_usage_idx_target_source", columnList = "companyId, targetType, targetCode, targetTransId, sourceType, sourceCode, sourceTransId"),
                @Index(name = "ref_usage_idx_create_date", columnList = "companyId, createDate")
        })
@Builder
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

    @Column(name = "quantity", nullable = false)
    Double quantity;

    // Don vi hien tai
    @Column(name = "unit", length = 50, nullable = false)
    String unit;

    // So luong co so da quy doi
    @Column(name = "base_quantity", nullable = false)
    Double baseQuantity;

    // Don vi co so
    @Column(name = "base_unit", length = 50, nullable = false)
    String baseUnit;

}
