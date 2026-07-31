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

    // Phan tram chiet khau (%)
    @Schema(description = "Phần trăm chiết khấu")
    BigDecimal discountPercent;

    // So tien chiet khau
    @Schema(description = "Số tiền chiết khấu")
    BigDecimal discount;

    // Don gia sau cung (sau chiet khau)
    @Schema(description = "Đơn giá sau cùng")
    BigDecimal finalUnitCost;

    // Loai thue (VD: VAT, IMPORT...)
    @Schema(description = "ID tax type")
    String taxType;

    // Ty le thue (%)
    @Builder.Default
    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal taxRate = BigDecimal.valueOf(0.10); // Mac dinh 10%

    // Don gia sau cung (sau chiet khau)
    public BigDecimal getFinalUnitCost() {
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;

        // 1. Uu tien discountPercent > 0 neu truyen
        if (discountPercent != null && discountPercent.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal rate = discountPercent.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
            return cost.subtract(cost.multiply(rate)).setScale(2, RoundingMode.HALF_UP);
        }

        // 2. Neu truyen discount (so tien chiet khau > 0)
        if (discount != null && discount.compareTo(BigDecimal.ZERO) > 0 && quantity != null && quantity.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal discPerUnit = discount.divide(quantity, 6, RoundingMode.HALF_UP);
            return cost.subtract(discPerUnit).setScale(2, RoundingMode.HALF_UP);
        }

        // 3. Neu truyen finalUnitCost hop le (> 0 va < unitCost)
        if (finalUnitCost != null && finalUnitCost.compareTo(BigDecimal.ZERO) > 0 && finalUnitCost.compareTo(cost) < 0) {
            return finalUnitCost.setScale(2, RoundingMode.HALF_UP);
        }

        return (finalUnitCost != null && finalUnitCost.compareTo(BigDecimal.ZERO) > 0) ? finalUnitCost.setScale(2, RoundingMode.HALF_UP) : cost.setScale(2, RoundingMode.HALF_UP);
    }

    // So tien chiet khau
    public BigDecimal getDiscount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;

        // 1. Uu tien discountPercent > 0 neu truyen
        if (discountPercent != null && discountPercent.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal rate = discountPercent.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
            return cost.multiply(qty).multiply(rate).setScale(2, RoundingMode.HALF_UP);
        }

        // 2. Neu truyen discount > 0
        if (discount != null && discount.compareTo(BigDecimal.ZERO) > 0) {
            return discount.setScale(2, RoundingMode.HALF_UP);
        }

        // 3. Neu finalUnitCost < unitCost
        if (finalUnitCost != null && finalUnitCost.compareTo(BigDecimal.ZERO) > 0 && finalUnitCost.compareTo(cost) < 0) {
            return cost.subtract(finalUnitCost).multiply(qty).setScale(2, RoundingMode.HALF_UP);
        }

        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    // Thanh tien nguyen te truoc chiet khau = Don gia * So luong
    public BigDecimal getTotalAmountBeforeDiscount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;
        return cost.multiply(qty).setScale(2, RoundingMode.HALF_UP);
    }

    // Thanh tien (sau chiet khau) = Don gia sau chiet khau * So luong
    public BigDecimal getTotalAmount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal fCost = getFinalUnitCost();
        return fCost.multiply(qty).setScale(2, RoundingMode.HALF_UP);
    }

    // Tien thue = Tong tien (sau chiet khau) * Thue suat
    public BigDecimal getTaxAmount() {
        BigDecimal rate = taxRate != null ? taxRate : BigDecimal.ZERO;

        // taxRate la %, VD: 10 -> 10%
        BigDecimal decimalRate = rate.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);

        return getTotalAmount()
                .multiply(decimalRate)
                .setScale(2, RoundingMode.HALF_UP);
    }

    // Tong sau thue = Tong tien (sau chiet khau) + Tien thue
    public BigDecimal getTotalAmountAfterTax() {
        return getTotalAmount().add(getTaxAmount()).setScale(2, RoundingMode.HALF_UP);
    }

}
