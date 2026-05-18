package com.xdp.po.dto.search;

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
public class PoHeaderSearch extends BasicSearch {

    @Builder.Default
    String supplier = DEFAULT_STRING;

    @Builder.Default
    Set<String> suppliers = DEFAULT_STRING_SET;

    @Builder.Default
    Instant fromOrderDate = Instant.EPOCH;

    Instant toOrderDate;

    @Builder.Default
    String orderStatus = DEFAULT_STRING;

    public void setOrderStatus(String orderStatus) {
        this.orderStatus = ObjectUtils.isEmpty(orderStatus) ? DEFAULT_STRING : orderStatus;
    }

    public void setSupplier(String supplier) {
        this.supplier = ObjectUtils.isEmpty(supplier) ? DEFAULT_STRING : supplier;
    }

    public void setSuppliers(Set<String> suppliers) {
        this.suppliers = ObjectUtils.isEmpty(suppliers) ? DEFAULT_STRING_SET : suppliers;
    }

}
