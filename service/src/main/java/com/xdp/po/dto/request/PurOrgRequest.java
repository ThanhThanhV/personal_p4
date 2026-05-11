package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Dữ liệu tạo/cập nhật tổ chức mua hàng (PurOrg Request)")
public class PurOrgRequest {
    @Schema(description = "ID tổ chức mua hàng (khi cập nhật)", example = "10")
    private Long id;
    @Schema(description = "ID tổ chức cha", example = "1")
    private Long parentId;
    @Schema(description = "Tên tổ chức mua hàng", example = "Phòng mua hàng")
    private String name;
    @Schema(description = "Mã tổ chức mua hàng", example = "ORG-001")
    private String code;
    @Schema(description = "Loại tổ chức", example = "DEPARTMENT")
    private String type;
    @Schema(description = "Dữ liệu đa ngôn ngữ (locale key-value)")
    private Map<String, Object> locale;
    @Schema(description = "Diễn giải / ghi chú", example = "Tổ chức mua hàng chính")
    private String description;
    @Builder.Default
    @Schema(description = "Trạng thái (0 = Khóa, 1 = Hoạt động)", example = "1")
    private Integer status = ApplicationConstants.ENTITY_ACTIVE;

    @Schema(description = "Danh sách ID tổ chức con")
    private List<Long> orgs;
}
