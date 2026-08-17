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
import lombok.experimental.FieldDefaults;

import static lombok.AccessLevel.PRIVATE;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = PRIVATE)
@Schema(description = "Yêu cầu thực hiện thao tác hỗ trợ trên chứng từ")
public class SupportProcessRequest {

    @NotBlank
    @Schema(description = "Loại chứng từ", example = "PR", allowableValues = {"PR", "PO", "GR"})
    String type;

    @NotNull
    @Positive
    @Schema(description = "ID chứng từ cần hỗ trợ", example = "634326112554496")
    Long id;

    @NotBlank
    @Schema(description = "Khóa xác thực dành cho API hỗ trợ", example = "hieuboy")
    String key;

    @Builder.Default
    @Schema(
            description = "Có hủy workflow cùng chứng từ hay không; mặc định true để giữ tương thích",
            example = "true",
            defaultValue = "true"
    )
    Boolean cancelWorkflow = true;
}
