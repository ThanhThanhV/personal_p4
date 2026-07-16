package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Yêu cầu ghi nhận sử dụng tham chiếu")
public class RefUsageRequest<SRC extends BaseTransactionDTO, TAR extends BaseTransactionDTO> {

    @Builder.Default
    @Schema(description = "Thông tin show error")
    boolean showError = false;

    @Schema(description = "Thông tin type")
    String type;

    // Loai Nguon
    @Schema(description = "ID source type")
    String sourceType;

    // Ma phieu cua Nguon
    @Schema(description = "Mã source code")
    String sourceCode;

    @Builder.Default
    @Schema(description = "ID source trans ids")
    Set<Long> sourceTransIds = new HashSet<>();

    // Danh sach giao dich Nguon
    @Builder.Default
    @Schema(description = "ID source transactions")
    List<SRC> sourceTransactions = new ArrayList<>();

    // Loai Dich
    @Schema(description = "Thông tin target type")
    String targetType;

    // Ma phieu cua Dich
    @Schema(description = "Mã target code")
    String targetCode;

    @Builder.Default
    @Schema(description = "ID target trans ids")
    Set<Long> targetTransIds = new HashSet<>();

    // Danh sach giao dich Dich
    @Builder.Default
    @Schema(description = "Thông tin target transactions")
    List<TAR> targetTransactions = new ArrayList<>();

    @Builder.Default
    @Schema(description = "ID tolerance config by trans id")
    Map<Long, ToleranceConfigDTO> toleranceConfigByTransId = new HashMap<>();

}
