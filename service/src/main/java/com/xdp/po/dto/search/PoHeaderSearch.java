package com.xdp.po.dto.search;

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
@Schema(description = "Bộ lọc đơn mua hàng")
public class PoHeaderSearch extends BasicSearch {

    @Builder.Default
    @Schema(description = "Thông tin supplier")
    String supplier = DEFAULT_STRING;

    @Builder.Default
    @Schema(description = "Thông tin suppliers")
    Set<String> suppliers = DEFAULT_STRING_SET;

    @Builder.Default
    @Schema(description = "ID from order date")
    Instant fromOrderDate = Instant.EPOCH;

    @Schema(description = "Ngày hoặc thời điểm to order date")
    Instant toOrderDate;

    @Builder.Default
    @Schema(description = "Trạng thái order status")
    String orderStatus = DEFAULT_STRING;

    @Schema(description = "Chỉ lấy các dòng còn số lượng")
    Boolean remainingOnly;

    public boolean isRemainingOnly() {
        return Boolean.TRUE.equals(remainingOnly) || isRemainingStock();
    }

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
