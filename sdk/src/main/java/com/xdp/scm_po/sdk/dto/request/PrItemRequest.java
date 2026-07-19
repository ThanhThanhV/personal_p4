package com.xdp.scm_po.sdk.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Ban sao cua com.xdp.scm_inv.sdk.dto.request.TransactionRequest - than "item" cua PrCreateRequest.
 * "type" khong can truyen, PrHeaderController.createV2 tu gan lai type=PR tren server.
 */
@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Danh sách dòng chi tiết PR gửi kèm khi tạo mới")
public class PrItemRequest {

    @Builder.Default
    boolean showError = false;

    @Builder.Default
    boolean restore = false;

    @Builder.Default
    Set<Long> deleteIds = Set.of(-1L);

    @Builder.Default
    List<PrTransactionDTO> transactions = Collections.emptyList();

}
