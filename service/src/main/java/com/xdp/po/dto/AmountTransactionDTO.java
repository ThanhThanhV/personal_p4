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
/**
 * Quy tac tinh tien dung chung cho PO/GR.
 *
 * <p>Precision luu DB:
 * <ul>
 *     <li>discountPercent: scale 12</li>
 *     <li>cac truong tien: scale 6</li>
 * </ul>
 * Gia tri phan tram phai duoc chuan hoa truoc khi tinh de lan tao dau tien va
 * lan tinh lai sau khi doc DB cho cung mot ket qua.
 *
 * <p>Vi du sai so tung xay ra:
 * <pre>
 * unitCost = 27000, quantity = 1, discount = 2000
 * discountPercent chinh xac = 2000 / 27000 * 100 = 7.407407407407... (vo han tuan hoan)
 *
 * Neu DB chi luu scale 6:
 * discountPercent = 7.407407
 * discount tinh lai = 27000 * 7.407407 / 100 = 1999.999890
 * finalUnitCost = 25000.000110
 * tax 8% = 2000.000009
 * totalAfterTax = 27000.000119
 *
 * Khi luu scale 12 va tinh bang dung gia tri se luu:
 * discountPercent = 7.407407407407
 * discount scale 6 = 2000.000000
 * finalUnitCost scale 6 = 25000.000000
 * </pre>
 *
 * <p>Cac nguyen tac phong ngua sai so:
 * <ul>
 *     <li>Khong tinh bang precision cao hon roi moi cat precision luc ghi DB.</li>
 *     <li>Luon chuan hoa input theo scale DB truoc phep tinh dau tien.</li>
 *     <li>Tat ca create/update/clone/import phai luu discountPercent tu calculator nay.</li>
 *     <li>Khong tu y giam DISCOUNT_PERCENT_SCALE neu chua test vong save-load-save.</li>
 *     <li>Khi doi scale entity, phai doi dong thoi cot po_transaction va gr_transaction.</li>
 *     <li>Voi tong truoc chiet khau rat lon, can danh gia lai scale; scale 12 khong an toan vo han.</li>
 * </ul>
 *
 * <p>Thu tu xac dinh chiet khau hien tai:
 * <ol>
 *     <li>discountPercent &gt; 0: discount = unitCost * quantity * discountPercent / 100</li>
 *     <li>discount &gt; 0: finalUnitCost = unitCost - discount / quantity</li>
 *     <li>finalUnitCost &gt; 0 va nho hon unitCost: discount = (unitCost - finalUnitCost) * quantity</li>
 *     <li>Khong co chiet khau: discount = 0, finalUnitCost = unitCost</li>
 * </ol>
 *
 * <p>Cac cong thuc con lai:
 * <ul>
 *     <li>totalAmount = finalUnitCost * quantity</li>
 *     <li>taxAmount = totalAmount * taxRate / 100</li>
 *     <li>totalAmountAfterTax = totalAmount + taxAmount</li>
 * </ul>
 */
public class AmountTransactionDTO {

    // Phai khop voi scale cac cot discount/final_unit_cost/total/tax trong DB.
    public static final int MONEY_SCALE = 6;

    // Phai khop voi discount_percent cua ca po_transaction va gr_transaction.
    // Scale 12 du cho case nghiep vu hien tai; tang scale neu gross amount co the rat lon.
    public static final int DISCOUNT_PERCENT_SCALE = 12;
    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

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

    // Don gia sau cung: uu tien percent, sau do discount, sau do gia FE truyen.
    @Schema(description = "Đơn giá sau cùng")
    BigDecimal finalUnitCost;

    // Loai thue (VD: VAT, IMPORT...)
    @Schema(description = "ID tax type")
    String taxType;

    // Ty le thue (%)
    @Builder.Default
    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal taxRate = BigDecimal.valueOf(0.10); // Mac dinh 10%

    /**
     * Chuan hoa theo precision cua cot DB truoc khi tinh va truoc khi luu.
     * Nhu vay cung mot discountPercent se cho cung ket qua o lan tao va cac lan cap nhat sau.
     */
    public BigDecimal getDiscountPercent() {
        return discountPercent == null
                ? null
                : discountPercent.setScale(DISCOUNT_PERCENT_SCALE, ROUNDING_MODE);
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, ROUNDING_MODE);
    }

    // Don gia sau cung (sau chiet khau)
    public BigDecimal getFinalUnitCost() {
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;

        // 1. Uu tien discountPercent > 0 neu truyen
        BigDecimal normalizedDiscountPercent = getDiscountPercent();
        if (normalizedDiscountPercent != null && normalizedDiscountPercent.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal rate = normalizedDiscountPercent.divide(BigDecimal.valueOf(100));
            return money(cost.subtract(cost.multiply(rate)));
        }

        // 2. Neu truyen discount (so tien chiet khau > 0)
        if (discount != null && discount.compareTo(BigDecimal.ZERO) > 0 && quantity != null && quantity.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal discPerUnit = discount.divide(quantity, MONEY_SCALE, ROUNDING_MODE);
            return money(cost.subtract(discPerUnit));
        }

        // 3. Neu truyen finalUnitCost hop le (> 0 va < unitCost)
        if (finalUnitCost != null && finalUnitCost.compareTo(BigDecimal.ZERO) > 0 && finalUnitCost.compareTo(cost) < 0) {
            return money(finalUnitCost);
        }

        return money((finalUnitCost != null && finalUnitCost.compareTo(BigDecimal.ZERO) > 0) ? finalUnitCost : cost);
    }

    // Tong tien chiet khau: uu tien percent, sau do discount, sau do suy ra tu gia cuoi.
    public BigDecimal getDiscount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;

        // 1. Uu tien discountPercent > 0 neu truyen
        BigDecimal normalizedDiscountPercent = getDiscountPercent();
        if (normalizedDiscountPercent != null && normalizedDiscountPercent.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal rate = normalizedDiscountPercent.divide(BigDecimal.valueOf(100));
            return money(cost.multiply(qty).multiply(rate));
        }

        // 2. Neu truyen discount > 0
        if (discount != null && discount.compareTo(BigDecimal.ZERO) > 0) {
            return money(discount);
        }

        // 3. Neu finalUnitCost < unitCost
        if (finalUnitCost != null && finalUnitCost.compareTo(BigDecimal.ZERO) > 0 && finalUnitCost.compareTo(cost) < 0) {
            return money(cost.subtract(finalUnitCost).multiply(qty));
        }

        return money(BigDecimal.ZERO);
    }

    // Thanh tien truoc chiet khau = Don gia * So luong.
    public BigDecimal getTotalAmountBeforeDiscount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal cost = unitCost != null ? unitCost : BigDecimal.ZERO;
        return money(cost.multiply(qty));
    }

    // Thanh tien sau chiet khau = Don gia sau cung * So luong.
    public BigDecimal getTotalAmount() {
        BigDecimal qty = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal fCost = getFinalUnitCost();
        return money(fCost.multiply(qty));
    }

    // Tien thue = Thanh tien sau chiet khau * Thue suat / 100.
    public BigDecimal getTaxAmount() {
        BigDecimal rate = taxRate != null ? taxRate : BigDecimal.ZERO;

        // taxRate la %, VD: 10 -> 10%
        BigDecimal decimalRate = rate.divide(BigDecimal.valueOf(100));

        return money(getTotalAmount().multiply(decimalRate));
    }

    // Tong sau thue = Thanh tien sau chiet khau + Tien thue.
    public BigDecimal getTotalAmountAfterTax() {
        return money(getTotalAmount().add(getTaxAmount()));
    }

}
