package com.xdp.po.dto;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Optional;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Thong tin con lai
public class RemainingInfoDTO {

    Double totalQuantity;

    Double draftQuantity;

    Double usedQuantity;

    Double otherDraftQuantity;

    Double otherUsedQuantity;

    Double remainingQuantity;

    Double otherRemainQuantity;

    public RemainingInfoDTO(Double totalQuantity, Double draftQuantity, Double usedQuantity) {
        totalQuantity = Optional.ofNullable(totalQuantity).orElse(0.0);
        draftQuantity = Optional.ofNullable(draftQuantity).orElse(0.0);
        usedQuantity = Optional.ofNullable(usedQuantity).orElse(0.0);

        this.totalQuantity = totalQuantity;
        this.draftQuantity = draftQuantity;
        this.usedQuantity = usedQuantity;
        this.remainingQuantity = totalQuantity - draftQuantity - usedQuantity;
    }

}
