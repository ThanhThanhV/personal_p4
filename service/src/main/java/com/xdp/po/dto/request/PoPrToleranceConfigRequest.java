package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Yêu cầu cấu hình ngưỡng chênh lệch PO vs PR theo công ty")
public class PoPrToleranceConfigRequest {

    @NotNull
    @DecimalMin(value = "0", inclusive = true)
    @DecimalMax(value = "100", inclusive = true)
    @Schema(description = "Mức % giá trị PO được phép vượt PR")
    private BigDecimal tolerancePercent;

    @NotNull
    @DecimalMin(value = "0", inclusive = true)
    @Schema(description = "Mức chênh lệch tuyệt đối tối đa (VNĐ) / item")
    private BigDecimal toleranceAmount;

    @Schema(description = "Ghi chú")
    private String description;

    @Schema(description = "Trạng thái (1: hoạt động, 0: không hoạt động)")
    private Integer status;

    @NotBlank
    @Pattern(regexp = "PERCENT|AMOUNT|BOTH", message = "checkType phải là PERCENT, AMOUNT hoặc BOTH")
    @Schema(description = "Điều kiện áp dụng: PERCENT (chỉ %), AMOUNT (chỉ giá trị tuyệt đối), BOTH (cả 2 - AND)")
    private String checkType;
}
