package com.xdp.po.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Optional;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Thong tin con lai
public class RemainingInfoDTO {

    BigDecimal totalQuantity;

    BigDecimal draftQuantity;

    BigDecimal usedQuantity;

    BigDecimal otherDraftQuantity;

    BigDecimal otherUsedQuantity;

    BigDecimal remainingQuantity;

    BigDecimal otherRemainQuantity;

    BigDecimal maxAllowedQuantity;

    public RemainingInfoDTO(BigDecimal totalQuantity,
                            BigDecimal draftQuantity,
                            BigDecimal usedQuantity) {

        totalQuantity = Optional.ofNullable(totalQuantity).orElse(BigDecimal.ZERO);
        draftQuantity = Optional.ofNullable(draftQuantity).orElse(BigDecimal.ZERO);
        usedQuantity = Optional.ofNullable(usedQuantity).orElse(BigDecimal.ZERO);

        this.totalQuantity = totalQuantity;
        this.draftQuantity = draftQuantity;
        this.usedQuantity = usedQuantity;
        this.remainingQuantity = totalQuantity
                .subtract(draftQuantity)
                .subtract(usedQuantity);
    }

    public RemainingInfoDTO(BigDecimal totalQuantity,
                            BigDecimal draftQuantity,
                            BigDecimal usedQuantity,
                            BigDecimal maxAllowedQuantity) {

        BigDecimal total = Optional.ofNullable(totalQuantity).orElse(BigDecimal.ZERO);
        BigDecimal draft = Optional.ofNullable(draftQuantity).orElse(BigDecimal.ZERO);
        BigDecimal used = Optional.ofNullable(usedQuantity).orElse(BigDecimal.ZERO);
        BigDecimal maxAllowed = Optional.ofNullable(maxAllowedQuantity).orElse(BigDecimal.ZERO);

        this.totalQuantity = total;
        this.draftQuantity = draft;
        this.usedQuantity = used;
        this.maxAllowedQuantity = maxAllowed;

        if (maxAllowed.compareTo(BigDecimal.ZERO) > 0) {
            this.remainingQuantity = maxAllowed
                    .subtract(draft)
                    .subtract(used);
        } else {
            this.remainingQuantity = total
                    .subtract(draft)
                    .subtract(used);
        }
    }

}
