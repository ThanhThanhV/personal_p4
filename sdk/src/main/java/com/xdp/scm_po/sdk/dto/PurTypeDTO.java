package com.xdp.scm_po.sdk.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Loại mua hàng (Purchase Type) - cấu hình loại quy trình mua hàng")
// Loai mua hang
public class PurTypeDTO extends XDPBaseDTO {

    @Schema(description = "Mã loại mua hàng", example = "centralized")
    String code;

    @Schema(description = "Tên loại mua hàng", example = "Mua sắm tập trung")
    String name;

    @Schema(description = "Phân loại: Mua sắm tập trung (centralized) / Bộ phận tự thực hiện (decentralized)", example = "centralized")
    // Loai mua hang: Mua sắm tập trung / Bộ phận tự thực hiện (Centralized/Decentralized)
    String type;

    @Schema(description = "Thời gian chờ xử lý (giây/giờ)", example = "86400")
    // Thoi gian cho
    Long duration;

    @Schema(description = "Loại giao dịch từ danh mục", example = "PURCHASE_ORDER")
    // Loai giao dich lay tu MD
    String transType;

    @Schema(description = "Loại mặt hàng áp dụng", example = "MATERIAL")
    String itemType;

    @Schema(description = "Diễn giải / ghi chú loại mua hàng", example = "Quy trình mua sắm tập trung")
    String description;

    public PurTypeDTO(
            Long id, String code, String name, String type, Long duration,
            String transType, String itemType, String description,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.duration = duration;
        this.transType = transType;
        this.itemType = itemType;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }
}
