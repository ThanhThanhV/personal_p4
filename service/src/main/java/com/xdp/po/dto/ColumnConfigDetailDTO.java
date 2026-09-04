package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.model.ColumnConfigDetail;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Cấu hình của một cột trong danh sách")
public class ColumnConfigDetailDTO {

    @Schema(description = "Id dòng cấu hình cột")
    private Long id;

    @Schema(description = "Id cấu hình cha")
    private Long columnConfigId;

    @NotBlank
    @Schema(description = "Mã cột, trùng với key của cột phía FE")
    private String columnName;

    @Schema(description = "Độ rộng cột (px)")
    private Double columnWidth;

    @Schema(description = "Vị trí cột, tính từ 0")
    private Integer columnOrder;

    @Schema(description = "Trạng thái cột (1: đang hiện, 0: đang ẩn)")
    private Integer status;

    public static ColumnConfigDetailDTO of(ColumnConfigDetail entity) {
        return ColumnConfigDetailDTO.builder()
                .id(entity.getId())
                .columnConfigId(entity.getColumnConfigId())
                .columnName(entity.getColumnName())
                .columnWidth(entity.getColumnWidth())
                .columnOrder(entity.getColumnOrder())
                .status(entity.getStatus())
                .build();
    }
}
