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
@Schema(description = "Bộ lọc báo giá")
public class QuotationSearch extends BasicSearch {

    @Builder.Default
    @Schema(description = "Thông tin supplier")
    String supplier = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Thông tin suppliers")
    Set<String> suppliers = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID from expired date")
    Instant fromExpiredDate = Instant.EPOCH;

    @Schema(description = "Ngày hoặc thời điểm to expired date")
    Instant toExpiredDate;

    public void setSupplier(String supplier) {
        this.supplier = ObjectUtils.isEmpty(supplier) ? DEFAULT_STRING : supplier;
    }

    public void setSuppliers(Set<String> suppliers) {
        this.suppliers = ObjectUtils.isEmpty(suppliers) ? DEFAULT_STRING_SET : suppliers;
    }
}
