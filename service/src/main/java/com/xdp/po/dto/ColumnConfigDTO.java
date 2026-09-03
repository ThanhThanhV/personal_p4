package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.model.ColumnConfig;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Dùng chung cho cả request và response của API column-config.
 *
 * FE luôn gửi lên TOÀN BỘ cột (cả cột đang ẩn) kèm status thật, để BE giữ đúng columnOrder cho
 * cột ẩn. Nếu chỉ gửi cột đang hiện thì cột ẩn mất vị trí và lần tải sau sẽ bị dồn xuống cuối.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Cấu hình hiển thị cột của một danh sách, theo từng người dùng")
public class ColumnConfigDTO {

    @Schema(description = "Id cấu hình")
    private Long id;

    @NotNull
    @Schema(description = "Loại danh sách áp dụng cấu hình (1: danh sách PO)")
    private Integer objectTypeId;

    @Schema(description = "Id người dùng sở hữu cấu hình; bỏ trống thì lấy theo header uid")
    private String userId;

    @Valid
    @Schema(description = "Danh sách cột, theo thứ tự hiển thị")
    private List<ColumnConfigDetailDTO> columnConfigDetailDTOS;

    public static ColumnConfigDTO of(ColumnConfig entity, List<ColumnConfigDetailDTO> details) {
        return ColumnConfigDTO.builder()
                .id(entity == null ? null : entity.getId())
                .objectTypeId(entity == null ? null : entity.getObjectTypeId())
                .userId(entity == null ? null : entity.getUserId())
                .columnConfigDetailDTOS(details)
                .build();
    }
}
