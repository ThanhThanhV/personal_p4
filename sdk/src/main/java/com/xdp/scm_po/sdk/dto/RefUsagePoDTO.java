package com.xdp.scm_po.sdk.dto;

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
public class RefUsagePoDTO extends XDPBaseDTO {

    // Loai Nguon tham chieu PR
    String sourceType;

    // Ma header cua giao dich Nguon
    String sourceCode;

    // ID cua giao dich Nguon
    Long sourceTransId;

    // Loai Dich tham chieu PO
    String targetType;

    // ID cua giao dich Dich
    String targetCode;

    // ID cua giao dich Dich
    Long targetTransId;

    String targetItemCode;

    BigDecimal quantity;

    BigDecimal remainQuantity;

    // Don vi hien tai
    String unit;

    // So luong co so da quy doi
    BigDecimal baseQuantity;

    // Don vi co so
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
