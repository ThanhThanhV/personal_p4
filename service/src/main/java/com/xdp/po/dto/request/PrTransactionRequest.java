package com.xdp.po.dto.request;

import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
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
public class PrTransactionRequest {

    boolean showError;

    @Builder.Default
    Set<Long> deleteIds = Set.of(-1L);

    List<PrTransactionDTO> transactions;

    public Set<Long> getDeleteIds() {
        return ObjectUtils.isEmpty(deleteIds) ? Set.of(-1L) : deleteIds;
    }

}
