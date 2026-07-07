package com.xdp.po.dto.search;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PrHeaderSearch extends BasicSearch {

    @Builder.Default
    String supplier = DEFAULT_STRING;

    @Builder.Default
    Instant fromRequestDate = Instant.EPOCH;

    Instant toRequestDate;

    @Builder.Default
    String requestStatus = DEFAULT_STRING;

    @Builder.Default
    Long purOrgId = DEFAULT_LONG;

    @Builder.Default
    Long purGroupId = DEFAULT_LONG;

    public void setRequestStatus(String requestStatus) {
        this.requestStatus = ObjectUtils.isEmpty(requestStatus) ? DEFAULT_STRING : requestStatus;
    }

    public void setSupplier(String supplier) {
        this.supplier = ObjectUtils.isEmpty(supplier) ? DEFAULT_STRING : supplier;
    }

}
