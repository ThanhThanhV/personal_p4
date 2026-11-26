package com.xdp.po.dto.search;

import com.xdp.scm_po.sdk.dto.search.BasicSearch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.time.Instant;
import java.util.Set;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PriceListHeaderSearch extends BasicSearch {

    @Builder.Default
    @Schema(description = "ID suppliers")
    Set<String> suppliers = DEFAULT_STRING_SET;

    @Schema(description = "Loại mua hàng: Mua sắm tập trung (centralized) / Bộ phận tự thực hiện (decentralized)", example = "centralized")
    String purchaseType;

    @Builder.Default
    @Schema(description = "Ngày hoặc thời điểm from effective date")
    Instant fromEffectiveDate = Instant.EPOCH;

    @Schema(description = "Ngày hoặc thời điểm to effective date")
    Instant toEffectiveDate;

    public void setSuppliers(Set<String> suppliers) {
        this.suppliers = ObjectUtils.isEmpty(suppliers) ? DEFAULT_STRING_SET : suppliers;
    }
}
