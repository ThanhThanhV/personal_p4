package com.xdp.scm_po.sdk.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AmountTransactionDTO {

    // Số lượng
    BigDecimal quantity;

    // Đơn giá
    BigDecimal unitCost;

    // Loại thuế (VD: VAT, IMPORT...)
    String taxType;

    // Tỷ lệ thuế (%)
    @Builder.Default
    BigDecimal taxRate = BigDecimal.valueOf(0.10); // Mặc định 10%

    // Thành tiền = đơn giá * số lượng
    public BigDecimal getTotalAmount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;
        return cost.multiply(qty).setScale(2, RoundingMode.HALF_UP);
    }

    // Tiền thuế = tổng * thuế suất
    public BigDecimal getTaxAmount() {
        BigDecimal rate = taxRate != null ? taxRate : BigDecimal.ZERO;
        return getTotalAmount().multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    // Tổng sau thuế = tổng + thuế
    public BigDecimal getTotalAmountAfterTax() {
        return getTotalAmount().add(getTaxAmount()).setScale(2, RoundingMode.HALF_UP);
    }

}
