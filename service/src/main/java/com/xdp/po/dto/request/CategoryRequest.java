package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Dữ liệu tạo/cập nhật danh mục (Category Request)")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CategoryRequest {

    @Schema(description = "ID danh mục (khi cập nhật)", example = "200")
    Long id;

    @Schema(description = "ID danh mục cha", example = "10")
    Long parentId;

    @Schema(description = "Tên danh mục", example = "Nhà cung cấp")
    String name;

    @Schema(description = "Mã mới chỉ gồm chữ ASCII, số và _; mã cũ có dấu chấm/gạch ngang được giữ nguyên khi sửa", example = "CAT_001")
    String code;

    @Schema(description = "Loại danh mục", example = "SUPPLIER")
    String type;

    @Schema(description = "Dữ liệu đa ngôn ngữ (locale key-value)")
    Map<String, Object> locale;

    @Schema(description = "Diễn giải / ghi chú", example = "Danh mục nhà cung cấp")
    String description;

    @Builder.Default
    @Schema(description = "Trạng thái (0 = Khóa, 1 = Hoạt động)", example = "1")
    Integer status = ApplicationConstants.ENTITY_ACTIVE;

}
