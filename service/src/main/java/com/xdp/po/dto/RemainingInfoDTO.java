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

    Double maxAllowedQuantity;

    public RemainingInfoDTO(Double totalQuantity, Double draftQuantity, Double usedQuantity) {
        totalQuantity = Optional.ofNullable(totalQuantity).orElse(0.0);
        draftQuantity = Optional.ofNullable(draftQuantity).orElse(0.0);
        usedQuantity = Optional.ofNullable(usedQuantity).orElse(0.0);

        this.totalQuantity = totalQuantity;
        this.draftQuantity = draftQuantity;
        this.usedQuantity = usedQuantity;
        this.remainingQuantity = totalQuantity - draftQuantity - usedQuantity;
    }

    public RemainingInfoDTO(Double totalQuantity,
                            Double draftQuantity,
                            Double usedQuantity,
                            Double maxAllowedQuantity
    ) {
        double total = Optional.ofNullable(totalQuantity).orElse(0.0);
        double draft = Optional.ofNullable(draftQuantity).orElse(0.0);
        double used = Optional.ofNullable(usedQuantity).orElse(0.0);
        double maxAllowed = Optional.ofNullable(maxAllowedQuantity).orElse(0.0);

        this.totalQuantity = total;
        this.draftQuantity = draft;
        this.usedQuantity = used;
        this.maxAllowedQuantity = maxAllowedQuantity;

        if (maxAllowed > 0) {
            this.remainingQuantity = maxAllowed - draft - used;
        } else {
            this.remainingQuantity = total - draft - used;
        }
    }

}
