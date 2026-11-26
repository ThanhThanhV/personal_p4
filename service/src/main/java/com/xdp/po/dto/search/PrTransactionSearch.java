package com.xdp.po.dto.search;

import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Bộ lọc chi tiết yêu cầu mua hàng")
public class PrTransactionSearch extends BasicSearch {

    @Schema(description = "ID header id")
    Long headerId;

    @Builder.Default
    @Schema(description = "Thông tin type")
    String type = DEFAULT_STRING;

    @Schema(description = "Ngày hoặc thời điểm from request date")
    Instant fromRequestDate;

    @Schema(description = "ID to request date")
    Instant toRequestDate;

    @Schema(description = "Ngày hoặc thời điểm from promise date")
    Instant fromPromiseDate;

    @Schema(description = "Ngày hoặc thời điểm to promise date")
    Instant toPromiseDate;

    public void setType(String type) {
        this.type = type == null ? "#" : type;
    }
}
