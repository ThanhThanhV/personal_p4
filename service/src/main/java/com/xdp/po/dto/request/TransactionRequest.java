package com.xdp.po.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Yêu cầu thao tác danh sách giao dịch")
public class TransactionRequest<H> {

    // Loai: HEADER/TRANSACTION
    @Schema(description = "Thông tin type")
    String type;

    // ID cua HEADER/TRANSACTION
    @Schema(description = "ID id")
    Long id;

    @Builder.Default
    @Schema(description = "ID show error")
    boolean showError = false;

    @Builder.Default
    @Schema(description = "ID delete ids")
    Set<Long> deleteIds = Set.of(-1L);

    @Schema(description = "Thông tin transactions")
    List<H> transactions;

    public Set<Long> getDeleteIds() {
        return ObjectUtils.isEmpty(deleteIds) ? Set.of(-1L) : deleteIds;
    }

}
