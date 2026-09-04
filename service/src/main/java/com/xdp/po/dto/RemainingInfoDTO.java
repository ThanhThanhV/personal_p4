package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Optional;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Thong tin con lai
@Schema(description = "Thông tin số lượng đã dùng và còn lại")
public class RemainingInfoDTO {

    @Schema(description = "Số lượng total quantity")
    BigDecimal totalQuantity;

    @Schema(description = "Số lượng draft quantity")
    BigDecimal draftQuantity;

    @Schema(description = "Số lượng used quantity")
    BigDecimal usedQuantity;

    @Schema(description = "ID other draft quantity")
    BigDecimal otherDraftQuantity;

    @Schema(description = "Số lượng other used quantity")
    BigDecimal otherUsedQuantity;

    @Schema(description = "Số lượng remaining quantity")
    BigDecimal remainingQuantity;

    @Schema(description = "Số lượng other remain quantity")
    BigDecimal otherRemainQuantity;

    @Schema(description = "ID max allowed quantity")
    BigDecimal maxAllowedQuantity;

    // Khong che PO vs PR theo GIA TRI (nhanh PR-PO, nguon po_pr_amount_usage) - song song voi cac
    // field quantity o tren (van dung cho nhanh PO-GR)
    @Schema(description = "Tổng giá trị PR")
    BigDecimal totalAmount;

    @Schema(description = "Giá trị đã dùng (các PO khác, kể cả nháp)")
    BigDecimal usedAmount;

    @Schema(description = "Giá trị còn lại có thể đặt")
    BigDecimal remainingAmount;

    @Schema(description = "Giá trị còn lại có thể đặt (dùng khi tạo dòng PO mới từ PR)")
    BigDecimal otherRemainAmount;

    private static BigDecimal toBigDecimal(Object val) {
        if (val == null) {
            return BigDecimal.ZERO;
        }
        if (val instanceof BigDecimal) {
            return (BigDecimal) val;
        }
        if (val instanceof Number) {
            if (val instanceof Long) {
                return BigDecimal.valueOf((Long) val);
            }
            if (val instanceof Integer) {
                return BigDecimal.valueOf((Integer) val);
            }
            return new BigDecimal(val.toString());
        }
        try {
            return new BigDecimal(val.toString());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    public RemainingInfoDTO(Object totalQuantity,
                            Object draftQuantity,
                            Object usedQuantity) {

        BigDecimal total = toBigDecimal(totalQuantity);
        BigDecimal draft = toBigDecimal(draftQuantity);
        BigDecimal used = toBigDecimal(usedQuantity);

        this.totalQuantity = total;
        this.draftQuantity = draft;
        this.usedQuantity = used;
        this.remainingQuantity = total
                .subtract(draft)
                .subtract(used);
    }

    public RemainingInfoDTO(Object totalQuantity,
                            Object draftQuantity,
                            Object usedQuantity,
                            Object maxAllowedQuantity) {

        BigDecimal total = toBigDecimal(totalQuantity);
        BigDecimal draft = toBigDecimal(draftQuantity);
        BigDecimal used = toBigDecimal(usedQuantity);
        BigDecimal maxAllowed = toBigDecimal(maxAllowedQuantity);

        this.totalQuantity = total;
        this.draftQuantity = draft;
        this.usedQuantity = used;
        this.maxAllowedQuantity = maxAllowed;

        if (maxAllowed.compareTo(BigDecimal.ZERO) > 0) {
            this.remainingQuantity = maxAllowed
                    .subtract(draft)
                    .subtract(used);
        } else {
            this.remainingQuantity = total
                    .subtract(draft)
                    .subtract(used);
        }
    }

}
