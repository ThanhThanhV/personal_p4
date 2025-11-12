package com.xdp.po.dto.request;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.util.List;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TransactionRequest<H> {

    // Loai: HEADER/TRANSACTION
    String type;

    // ID cua HEADER/TRANSACTION
    Long id;

    @Builder.Default
    boolean showError = false;

    @Builder.Default
    Set<Long> deleteIds = Set.of(-1L);

    List<H> transactions;

    public Set<Long> getDeleteIds() {
        return ObjectUtils.isEmpty(deleteIds) ? Set.of(-1L) : deleteIds;
    }

}
