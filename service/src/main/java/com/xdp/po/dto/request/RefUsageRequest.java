package com.xdp.po.dto.request;

import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RefUsageRequest<H extends BaseTransactionDTO, Z extends BaseTransactionDTO> {

    @Builder.Default
    boolean showError = false;

    String type;

    // Loai Nguon
    String sourceType;

    // Ma phieu cua Nguon
    String sourceCode;

    @Builder.Default
    Set<Long> sourceTransIds = new HashSet<>();

    // Danh sach giao dich Nguon
    @Builder.Default
    List<H> sourceTransactions = new ArrayList<>();

    // Loai Dich
    String targetType;

    // Ma phieu cua Dich
    String targetCode;

    @Builder.Default
    Set<Long> targetTransIds = new HashSet<>();

    // Danh sach giao dich Dich
    @Builder.Default
    List<Z> targetTransactions = new ArrayList<>();

}
