package com.xdp.scm_po.sdk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bang tham chieu so luong giua cac loai
@Schema(description = "Thông tin tham chiếu sử dụng chứng từ mua hàng")
public class RefUsagePoDTO extends XDPBaseDTO {

    // Loai Nguon tham chieu PR
    @Schema(description = "Thông tin source type")
    String sourceType;

    // Ma header cua giao dich Nguon
    @Schema(description = "Mã source code")
    String sourceCode;

    // ID cua giao dich Nguon
    @Schema(description = "ID source trans id")
    Long sourceTransId;

    // Loai Dich tham chieu PO
    @Schema(description = "Thông tin target type")
    String targetType;

    // ID cua giao dich Dich
    @Schema(description = "Mã target code")
    String targetCode;

    // ID cua giao dich Dich
    @Schema(description = "ID target trans id")
    Long targetTransId;

    @Schema(description = "Mã target item code")
    String targetItemCode;

    @Schema(description = "ID target item")
    Long targetItemId;

    @Schema(description = "Số lượng quantity")
    BigDecimal quantity;

    @Schema(description = "Số lượng remain quantity")
    BigDecimal remainQuantity;

    // Don vi hien tai
    @Schema(description = "ID unit")
    String unit;

    // So luong co so da quy doi
    @Schema(description = "Số lượng base quantity")
    BigDecimal baseQuantity;

    // Don vi co so
    @Schema(description = "Thông tin base unit")
    String baseUnit;

    public String buildUsageKey() {
        return String.join(
                "#",
                this.sourceType,
                this.sourceCode,
                String.valueOf(this.sourceTransId),
                this.targetType,
                this.targetCode,
                String.valueOf(this.targetTransId)
        );
    }

    public String buildUsedSourceKey() {
        return String.join(
                "#",
                this.sourceType,
                this.sourceCode,
                String.valueOf(this.sourceTransId),
                this.targetType
        );
    }

}
