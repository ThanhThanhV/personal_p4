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

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Yêu cầu hỗ trợ điều chỉnh loại mua hàng của PR")
public class SupportPurchaseTypeRequest {

    @NotBlank
    @Schema(description = "Loại chứng từ; API này chỉ hỗ trợ PR", example = "PR")
    String type;

    @NotNull
    @Positive
    @Schema(description = "ID PR cần điều chỉnh", example = "634326112554496")
    Long id;

    @NotBlank
    @Schema(description = "Khóa xác thực dành cho API hỗ trợ", example = "hieuboy")
    String key;

    @NotBlank
    @Schema(
            description = "Loại mua hàng cần cập nhật",
            example = "centralized",
            allowableValues = {"centralized", "decentralized"}
    )
    String purchaseType;
}
