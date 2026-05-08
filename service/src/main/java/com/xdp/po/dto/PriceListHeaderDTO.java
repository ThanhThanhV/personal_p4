package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.dto.projection.PriceListHeaderProjection;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Bảng giá mua hàng (Price List Header) - thông tin bảng giá áp dụng")
// Bang gia
public class PriceListHeaderDTO extends XDPBaseDTO {

    @Schema(description = "ID kiểm tra trùng lặp", example = "100001")
    Long checkId;

    @Schema(description = "Mã bảng giá", example = "PL-2026-001")
    String code;

    @Schema(description = "Tên bảng giá", example = "Bảng giá quý 2/2026")
    String name;

    @Schema(description = "Loại bảng giá", example = "PURCHASE")
    String type;

    @Schema(description = "Danh sách loại mua hàng áp dụng")
    List<String> purTypes;

    @Builder.Default
    @Schema(description = "Mức ưu tiên bảng giá (số càng nhỏ càng ưu tiên)", example = "1")
    Integer priority = 0;

    @Schema(description = "Nhà cung cấp áp dụng bảng giá", example = "VENDOR-001")
    String supplier;

    @Schema(description = "Ngày hiệu lực từ (bắt đầu)", example = "2026-01-01T00:00:00+0700")
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date fromEffectiveDate;

    @Schema(description = "Ngày hiệu lực đến (kết thúc)", example = "2026-12-31T00:00:00+0700")
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date toEffectiveDate;

    @Schema(description = "Diễn giải / ghi chú bảng giá", example = "Bảng giá vật tư quý 2/2026")
    String description;

    @Schema(description = "Danh sách dòng chi tiết giá vật tư")
    List<PriceListTransactionDTO> transactions;

    public static PriceListHeaderDTO toDTO(PriceListHeaderProjection p) {
        return PriceListHeaderDTO.builder()
                .id(p.getId())
                .code(p.getCode())
                .name(p.getName())
                .type(p.getType())
                .purTypes(p.getPurTypes())
                .supplier(p.getSupplier())
                .priority(p.getPriority())
                .fromEffectiveDate(p.getFromEffectiveDate())
                .toEffectiveDate(p.getToEffectiveDate())
                .description(p.getDescription())
                // Thong tin Audit
                .companyId(p.getCompanyId())
                .createDate(p.getCreateDate())
                .createBy(p.getCreateBy())
                .modifiedDate(p.getModifiedDate())
                .updateBy(p.getUpdateBy())
                .version(p.getVersion())
                .status(p.getStatus())
                .build();
    }

    public PriceListHeaderDTO(Long id, String code, String name, String type, String supplier, Integer priority,
                              Date fromEffectiveDate, Date toEffectiveDate, String description,
                              Long companyId, Date createDate, String createBy, Date modifiedDate,
                              String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.supplier = supplier;
        this.priority = priority;
        this.fromEffectiveDate = fromEffectiveDate;
        this.toEffectiveDate = toEffectiveDate;
        this.description = description;
        // Thong tin Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
