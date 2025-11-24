package com.xdp.scm_po.sdk.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RefUsageWithSummaryDTO {

    String sourceType;

    String sourceCode;

    Long sourceTransId;

    Double sourceQuantity;

    String sourceUnit;

    String targetType;

    String targetCode;

    Long targetTransId;

    Double targetQuantity;

    String targetUnit;

    Double remainQuantity;

    Integer status;

    public RefUsageWithSummaryDTO(
            String sourceType, String sourceCode, Long sourceTransId, Double sourceQuantity, String sourceUnit,
            String targetType, Double targetQuantity, String targetUnit, Double remainQuantity, Integer status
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

}
