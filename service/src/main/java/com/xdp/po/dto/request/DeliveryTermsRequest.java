package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Dữ liệu tạo/cập nhật điều khoản giao hàng (Delivery Terms Request)")
public class DeliveryTermsRequest {
    @Schema(description = "ID điều khoản giao hàng (khi cập nhật)", example = "50")
    private Long id;
    @Schema(description = "Mã điều khoản giao hàng", example = "FOB")
    private String code;
    @Schema(description = "Tên điều khoản giao hàng", example = "Free On Board")
    private String name;
    @Schema(description = "Loại điều khoản", example = "INTERNATIONAL")
    private String type;
    @Schema(description = "Diễn giải / ghi chú", example = "Giao tại cảng xuất")
    private String description;
    @Schema(description = "Dữ liệu đa ngôn ngữ (locale key-value)")
    private Map<String, Object> locale;
    @Builder.Default
    @Schema(description = "Trạng thái (0 = Khóa, 1 = Hoạt động)", example = "1")
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;
}
