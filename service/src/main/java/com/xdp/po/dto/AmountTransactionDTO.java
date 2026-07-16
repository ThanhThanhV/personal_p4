package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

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
@Schema(description = "Thông tin tính tiền giao dịch")
public class AmountTransactionDTO {

    // So luong
    @Schema(description = "Số lượng quantity")
    BigDecimal quantity;

    // Don gia
    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal unitCost;

    // Loai thue (VD: VAT, IMPORT...)
    @Schema(description = "ID tax type")
    String taxType;

    // Ty le thue (%)
    @Builder.Default
    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal taxRate = BigDecimal.valueOf(0.10); // Mac dinh 10%

    // Thanh tien = Don gia * So luong
    public BigDecimal getTotalAmount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;
        return cost.multiply(qty).setScale(2, RoundingMode.HALF_UP);
    }

    // Tien thue = Tong tien * Thue suat
    public BigDecimal getTaxAmount() {
        BigDecimal rate = taxRate != null ? taxRate : BigDecimal.ZERO;

        // taxRate la %, VD: 10 -> 10%
        BigDecimal decimalRate = rate.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);

        return getTotalAmount()
                .multiply(decimalRate)
                .setScale(2, RoundingMode.HALF_UP);
    }

    // Tong sau thue = Tong tien + Tien thue
    public BigDecimal getTotalAmountAfterTax() {
        return getTotalAmount().add(getTaxAmount()).setScale(2, RoundingMode.HALF_UP);
    }

}
