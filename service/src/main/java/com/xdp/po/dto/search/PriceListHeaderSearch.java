package com.xdp.po.dto.search;

import com.fasterxml.jackson.annotation.JsonFormat;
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
    Set<String> suppliers = DEFAULT_STRING_SET;

    @Builder.Default
    Set<String> purTypeCodes = DEFAULT_STRING_SET;

    @Builder.Default
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant fromEffectiveDate = Instant.EPOCH;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant toEffectiveDate;

    public void setSuppliers(Set<String> suppliers) {
        this.suppliers = ObjectUtils.isEmpty(suppliers) ? DEFAULT_STRING_SET : suppliers;
    }

    public void setPurTypeCodes(Set<String> purTypeCodes) {
        this.purTypeCodes = ObjectUtils.isEmpty(purTypeCodes) ? DEFAULT_STRING_SET : purTypeCodes;
    }

}
