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
@Schema(description = "Dữ liệu tạo/cập nhật danh mục (Category Request)")
public class CategoryRequest {
    @Schema(description = "ID danh mục (khi cập nhật)", example = "200")
    private Long id;
    @Schema(description = "ID danh mục cha", example = "10")
    private Long parentId;
    @Schema(description = "Tên danh mục", example = "Nhà cung cấp")
    private String name;
    @Schema(description = "Mã danh mục", example = "CAT-001")
    private String code;
    @Schema(description = "Loại danh mục", example = "SUPPLIER")
    private String type;
    @Schema(description = "Dữ liệu đa ngôn ngữ (locale key-value)")
    private Map<String, Object> locale;
    @Schema(description = "Diễn giải / ghi chú", example = "Danh mục nhà cung cấp")
    private String description;
    @Builder.Default
    @Schema(description = "Trạng thái (0 = Khóa, 1 = Hoạt động)", example = "1")
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;

}