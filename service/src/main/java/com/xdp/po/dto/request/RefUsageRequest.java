package com.xdp.po.dto.request;

import com.xdp.po.dto.config.ToleranceConfigDTO;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.*;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RefUsageRequest<SRC extends BaseTransactionDTO, TAR extends BaseTransactionDTO> {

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
    List<SRC> sourceTransactions = new ArrayList<>();

    // Loai Dich
    String targetType;

    // Ma phieu cua Dich
    String targetCode;

    @Builder.Default
    Set<Long> targetTransIds = new HashSet<>();

    // Danh sach giao dich Dich
    @Builder.Default
    List<TAR> targetTransactions = new ArrayList<>();

    @Builder.Default
    Map<Long, ToleranceConfigDTO> toleranceConfigByTransId = new HashMap<>();

}
