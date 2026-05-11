package com.xdp.po.dto.search;

import com.fasterxml.jackson.annotation.JsonFormat;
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
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant fromRequestDate = Instant.EPOCH;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant toRequestDate;

    @Builder.Default
    String requestStatus = DEFAULT_STRING;

    Long purOrgId;

    public void setRequestStatus(String requestStatus) {
        this.requestStatus = ObjectUtils.isEmpty(requestStatus) ? DEFAULT_STRING : requestStatus;
    }

    public void setSupplier(String supplier) {
        this.supplier = ObjectUtils.isEmpty(supplier) ? DEFAULT_STRING : supplier;
    }

}
