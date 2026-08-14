package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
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
@Schema(description = "Yêu cầu hỗ trợ điều chỉnh dung sai nhận hàng của PO")
public class SupportToleranceRequest {

    @NotBlank
    @Schema(description = "Loại chứng từ; API này chỉ hỗ trợ PO", example = "PO")
    String type;

    @NotNull
    @Positive
    @Schema(description = "ID PO cần điều chỉnh", example = "634326112554496")
    Long id;

    @NotBlank
    @Schema(description = "Khóa xác thực dành cho API hỗ trợ", example = "hieuboy")
    String key;

    @NotBlank
    @Schema(
            description = "Loại dung sai nhận hàng",
            example = "over_delivery",
            allowableValues = {"limited", "unlimited", "over_delivery", "missing_delivery"}
    )
    String toleranceType;

    @Schema(description = "Tỷ lệ dung sai; bắt buộc với over_delivery/missing_delivery", example = "10")
    BigDecimal toleranceRate;
}
