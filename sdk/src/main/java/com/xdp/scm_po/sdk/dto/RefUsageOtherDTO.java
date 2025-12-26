package com.xdp.scm_po.sdk.dto;

import com.xdp.lib.dto.RequestContext;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bang tham chieu so luong giua cac loai
public class RefUsageOtherDTO extends XDPBaseDTO {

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

    Long targetItemId;

    String targetItemCode;

    Double quantity;

    Double remainQuantity;

    // Don vi hien tai
    String unit;

    // So luong co so da quy doi
    Double baseQuantity;

    // Don vi co so
    String baseUnit;

    public void update(RequestContext context, RefUsageOtherDTO refUsageDTO) {
        this.quantity = refUsageDTO.getQuantity();
        this.unit = refUsageDTO.getUnit();
        this.baseQuantity = refUsageDTO.getBaseQuantity();
        this.baseUnit = refUsageDTO.getBaseUnit();

        // Audit
        this.setUpdateBy(context.getRequester());
        this.setModifiedDate(context.getRequestTime());
    }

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

}
