package com.xdp.po.dto.search;

import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Bộ lọc chi tiết đơn mua hàng")
public class PoTransactionSearch extends BasicSearch {

    @Schema(description = "ID po header id")
    Long poHeaderId;

    @Schema(description = "Thông tin item type")
    String itemType;
}
