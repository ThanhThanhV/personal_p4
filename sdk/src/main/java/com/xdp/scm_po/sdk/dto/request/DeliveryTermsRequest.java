package com.xdp.scm_po.sdk.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.PurchasingCatalogEntry;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Dữ liệu tạo/cập nhật điều khoản giao hàng (Delivery Terms Request)")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DeliveryTermsRequest {

    @Schema(description = "ID điều khoản giao hàng (khi cập nhật)", example = "50")
    Long id;

    @Schema(description = "Mã điều khoản giao hàng", example = "FOB")
    String code;

    @Schema(description = "Tên điều khoản giao hàng", example = "Free On Board")
    String name;

    @Schema(description = "Loại điều khoản", example = "INTERNATIONAL")
    String type;

    @Schema(description = "Diễn giải / ghi chú", example = "Giao tại cảng xuất")
    String description;

    @Schema(description = "Dữ liệu đa ngôn ngữ (locale key-value)")
    Map<String, Object> locale;

    @Builder.Default
    @Schema(description = "Trạng thái (0 = Khóa, 1 = Hoạt động)", example = "1")
    Integer status = PurchasingCatalogEntry.ACTIVE;
}
