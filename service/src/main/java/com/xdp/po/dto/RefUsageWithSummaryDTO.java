package com.xdp.po.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RefUsageWithSummaryDTO {

    String sourceType;

    String sourceCode;

    Long sourceTransId;

    BigDecimal sourceQuantity;

    String sourceUnit;

    String targetType;

    String targetCode;

    Long targetTransId;

    BigDecimal targetQuantity;

    String targetUnit;

    BigDecimal remainQuantity;

    String toleranceType;

    BigDecimal toleranceRate;

    Integer status;

    public RefUsageWithSummaryDTO(
            String sourceType, String sourceCode, Long sourceTransId, BigDecimal sourceQuantity, String sourceUnit,
            String targetType, BigDecimal targetQuantity, String targetUnit, BigDecimal remainQuantity, Integer status
    ) {
        this.sourceType = sourceType;
        this.sourceCode = sourceCode;
        this.sourceTransId = sourceTransId;
        this.sourceQuantity = sourceQuantity;
        this.sourceUnit = sourceUnit;
        this.targetType = targetType;
        this.targetQuantity = targetQuantity;
        this.targetUnit = targetUnit;
        this.remainQuantity = remainQuantity;
        this.status = status;
    }

    public RefUsageWithSummaryDTO(
            String sourceType, String sourceCode, Long sourceTransId, BigDecimal sourceQuantity, String sourceUnit,
            String targetType, BigDecimal targetQuantity, String targetUnit, BigDecimal remainQuantity, Integer status,
            String toleranceType, BigDecimal toleranceRate
    ) {
        this.sourceType = sourceType;
        this.sourceCode = sourceCode;
        this.sourceTransId = sourceTransId;
        this.sourceQuantity = sourceQuantity;
        this.sourceUnit = sourceUnit;
        this.targetType = targetType;
        this.targetQuantity = targetQuantity;
        this.targetUnit = targetUnit;
        this.remainQuantity = remainQuantity;
        this.status = status;
        this.toleranceType = toleranceType;
        this.toleranceRate = toleranceRate;
    }

}
