package com.xdp.po.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Dữ liệu tạo/cập nhật nhóm mua hàng (PurGroup Request)")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PurGroupRequest {

    @Schema(description = "ID nhóm mua hàng (khi cập nhật)", example = "100")
    Long id;

    @Schema(description = "ID nhóm cha", example = "10")
    Long parentId;

    @Schema(description = "Tên nhóm mua hàng", example = "Nhóm mua vật liệu")
    String name;

    @Schema(description = "Mã nhóm mua hàng", example = "GRP-001")
    String code;

    @Schema(description = "Loại nhóm", example = "MATERIAL")
    String type;

    @Schema(description = "Danh sách loại mua hàng thuộc nhóm: Mua sắm tập trung (centralized) / Bộ phận tự thực hiện (decentralized)", example = "[\"centralized\"]")
    List<String> purchaseTypes;

    @Schema(description = "Dữ liệu đa ngôn ngữ (locale key-value)")
    Map<String, Object> locale;

    @Schema(description = "Diễn giải / ghi chú", example = "Nhóm mua vật liệu sản xuất")
    String description;

    @Builder.Default
    @Schema(description = "Trạng thái (0 = Khóa, 1 = Hoạt động)", example = "1")
    Integer status = ApplicationConstants.ENTITY_ACTIVE;

    @Schema(description = "Danh sách ID tổ chức áp dụng")
    List<Long> orgs;

    @Schema(description = "Danh sách người liên quan (involves)")
    Map<String, List<String>> involves;

    @Builder.Default
    @Schema(description = "Phân quyền (READ_ONLY/READ_WRITE)", example = "READ_ONLY")
    String permission = ApplicationConstants.Permission.READ_ONLY.name();

}
