package com.xdp.scm_po.sdk.dto.request;

import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.Collections;
import java.util.List;
import java.util.Set;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Danh sách dòng chi tiết PO gửi kèm khi tạo mới")
public class PoItemRequest {
    @Builder.Default
    boolean showError = false;

    @Builder.Default
    boolean restore = false;

    @Builder.Default
    Set<Long> deleteIds = Set.of(-1L);

    @Builder.Default
    List<PoTransactionDTO> transactions = Collections.emptyList();
}
