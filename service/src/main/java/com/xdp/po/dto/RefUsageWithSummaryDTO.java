package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Quan hệ tham chiếu kèm thông tin tổng hợp")
public class RefUsageWithSummaryDTO {

    @Schema(description = "Thông tin source type")
    String sourceType;

    @Schema(description = "Mã source code")
    String sourceCode;

    @Schema(description = "ID source trans id")
    Long sourceTransId;

    @Schema(description = "ID source quantity")
    BigDecimal sourceQuantity;

    @Schema(description = "Thông tin source unit")
    String sourceUnit;

    @Schema(description = "Thông tin target type")
    String targetType;

    @Schema(description = "Mã target code")
    String targetCode;

    @Schema(description = "ID target trans id")
    Long targetTransId;

    @Schema(description = "Số lượng target quantity")
    BigDecimal targetQuantity;

    @Schema(description = "Thông tin target unit")
    String targetUnit;

    @Schema(description = "Số lượng remain quantity")
    BigDecimal remainQuantity;

    @Schema(description = "ID tolerance type")
    String toleranceType;

    @Schema(description = "Tỷ lệ tolerance rate")
    BigDecimal toleranceRate;

    @Schema(description = "Trạng thái status")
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
