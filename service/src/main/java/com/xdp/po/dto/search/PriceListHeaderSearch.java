package com.xdp.po.dto.search;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Date;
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
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date fromEffectiveDate = new Date(0);

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date toEffectiveDate;

    public void setSuppliers(Set<String> suppliers) {
        this.suppliers = ObjectUtils.isEmpty(suppliers) ? DEFAULT_STRING_SET : suppliers;
    }

    public void setPurTypeCodes(Set<String> purTypeCodes) {
        this.purTypeCodes = ObjectUtils.isEmpty(purTypeCodes) ? DEFAULT_STRING_SET : purTypeCodes;
    }

}
