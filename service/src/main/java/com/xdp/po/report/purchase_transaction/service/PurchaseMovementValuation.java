package com.xdp.po.report.purchase_transaction.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionMovement;
import com.xdp.po.utils.ApplicationConstants.Report;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransferType;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Tính số liệu báo cáo mua hàng từ các phân bổ lô do Kho cung cấp.
 *
 * <p>PO chịu trách nhiệm phân bổ tiền dòng gốc theo lượng lô, tính đơn giá và áp dấu.
 * Phải phân bổ trên toàn bộ lô của dòng Kho trước khi bỏ phần không thuộc mua hàng.
 * Hai vế điều chuyển được tính riêng để mỗi vế giữ đủ giá trị dòng gốc.</p>
 */
public final class PurchaseMovementValuation {

    private static final MathContext CALCULATION = MathContext.DECIMAL128;

    private PurchaseMovementValuation() {
    }

    /**
     * Gom các lô cùng dòng chứng từ và cùng vế điều chuyển để tính tiền một lần.
     * Kết quả chỉ giữ phần có duy nhất một GR mua hàng nguồn.
     */
    public static List<ValuedMovement> value(List<PurchaseTransactionMovement> raw) {
        Map<ValuationKey, List<PurchaseTransactionMovement>> byTransaction = new LinkedHashMap<>();

        for (PurchaseTransactionMovement movement : raw) {
            validateSource(movement);

            ValuationKey key = new ValuationKey(
                    movement.documentCode(),
                    movement.transactionId(),
                    movement.movementDirection()
            );
            byTransaction.computeIfAbsent(key, ignored -> new ArrayList<>()).add(movement);
        }

        List<ValuedMovement> result = new ArrayList<>();
        for (List<PurchaseTransactionMovement> lines : byTransaction.values()) {
            result.addAll(valueTransaction(lines));
        }

        return result;
    }

    /**
     * Phân bổ tiền một dòng Kho; vế xuất và vế nhập của điều chuyển đi qua method này riêng.
     */
    private static List<ValuedMovement> valueTransaction(List<PurchaseTransactionMovement> lines) {
        // Cố định thứ tự để lô nhận phần dư tiền không thay đổi theo thứ tự HTTP trả về.
        lines.sort(Comparator.comparing(PurchaseTransactionMovement::movementId));

        PurchaseTransactionMovement first = lines.getFirst();
        boolean normalizeMagnitude = !TransactionType.GR.getValue().equals(first.transaction());
        BigDecimal totalAmount = first.transactionAmount();

        // Invoice có thể lưu ADJ-OUT âm, DIRECT lại lưu độ lớn dương.
        // Chuẩn hóa trước khi áp dấu nghiệp vụ để không đảo một số âm thành tăng tiền.
        if (totalAmount != null && normalizeMagnitude) {
            totalAmount = totalAmount.abs();
        }

        BigDecimal totalQuantity = lines.stream()
                .map(PurchaseMovementValuation::reportQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        validateTransaction(lines, totalQuantity, totalAmount);

        BigDecimal allocated = BigDecimal.ZERO;
        List<ValuedMovement> result = new ArrayList<>();

        for (int index = 0; index < lines.size(); index++) {
            PurchaseTransactionMovement line = lines.get(index);
            BigDecimal quantity = reportQuantity(line);
            BigDecimal amount;

            if (totalAmount == null) {
                // NULL là chưa có tiền dòng gốc; snapshot bằng 0 vẫn phải giữ nguyên.
                if (line.unitCost() == null) {
                    throw new BusinessException(ValidationCode.report_purchase_transaction_invalid_source);
                }

                amount = quantity.multiply(line.unitCost());
                if (normalizeMagnitude) {
                    amount = amount.abs();
                }
            } else if (totalQuantity.signum() == 0) {
                // Điều chỉnh chỉ tiền: ghi một lần vào lô ID nhỏ nhất, không nhân theo số lô/serial.
                amount = index == 0 ? totalAmount : BigDecimal.ZERO;
            } else if (index == lines.size() - 1) {
                // Lô cuối nhận phần dư để tổng tiền lô bằng chính xác tiền dòng Kho.
                amount = totalAmount.subtract(allocated);
            } else {
                amount = totalAmount.multiply(quantity).divide(totalQuantity, CALCULATION);
            }

            allocated = allocated.add(amount);
            BigDecimal sign = BigDecimal.valueOf(reportSign(line));
            BigDecimal unitPrice = quantity.signum() == 0 ? null : amount.divide(quantity, CALCULATION);

            // Chỉ bỏ lô không mua sau khi đã tính phần tiền của nó trong tổng phân bổ.
            if (line.sourceCount() == 1) {
                result.add(new ValuedMovement(
                        line,
                        quantity.multiply(sign),
                        unitPrice,
                        amount.multiply(sign)
                ));
            }
        }

        return result;
    }

    /**
     * Các lô cùng dòng phải dùng một đơn vị, tiền tệ, nghiệp vụ và snapshot tiền nhất quán.
     */
    private static void validateTransaction(
            List<PurchaseTransactionMovement> lines,
            BigDecimal totalQuantity,
            BigDecimal totalAmount
    ) {
        PurchaseTransactionMovement first = lines.getFirst();
        Set<Long> movementIds = new HashSet<>();
        Set<String> sources = new HashSet<>();

        for (PurchaseTransactionMovement line : lines) {
            if (!movementIds.add(line.movementId())
                    || !Objects.equals(first.unit(), line.unit())
                    || !Objects.equals(first.currency(), line.currency())
                    || !Objects.equals(first.transaction(), line.transaction())
                    || first.reversal() != line.reversal()
                    || !sameAmount(first.transactionAmount(), line.transactionAmount())) {
                throw new BusinessException(ValidationCode.report_purchase_transaction_invalid_source);
            }

            String source = line.sourceCount() == 0
                    ? "NON-PURCHASE"
                    : line.sourceGrCode() + ":" + line.sourceGrTransactionId();
            sources.add(source);
        }

        // Không có lượng làm trọng số thì không thể chia tiền cho nhiều GR/supplier khác nhau.
        if (totalQuantity.signum() == 0
                && totalAmount != null
                && totalAmount.signum() != 0
                && sources.size() > 1) {
            throw new BusinessException(ValidationCode.report_purchase_transaction_ambiguous_source);
        }
    }

    /**
     * Từ chối dữ liệu thiếu hoặc mơ hồ, không tự chọn một GR để gán nhà cung cấp.
     */
    private static void validateSource(PurchaseTransactionMovement movement) {
        if (movement == null
                || movement.transactionId() == null
                || movement.movementId() == null
                || movement.documentDate() == null
                || movement.quantity() == null
                || movement.unit() == null
                || movement.itemCode() == null
                || movement.transaction() == null
                || !Report.PURCHASE_TRANSACTION_TYPES.contains(movement.transaction())
                || movement.sourceCount() < 0) {
            throw new BusinessException(ValidationCode.report_purchase_transaction_invalid_source);
        }

        if (movement.sourceCount() == 1
                && (movement.sourceGrCode() == null || movement.sourceGrTransactionId() == null)) {
            throw new BusinessException(ValidationCode.report_purchase_transaction_invalid_source);
        }

        boolean transfer = TransactionType.TRANSFER.getValue().equals(movement.transaction());
        boolean validDirection = TransferType.SOURCE.name().equals(movement.movementDirection())
                || TransferType.TARGET.name().equals(movement.movementDirection());

        if ((transfer && !validDirection) || (!transfer && movement.movementDirection() != null)) {
            throw new BusinessException(ValidationCode.report_purchase_transaction_invalid_source);
        }

        if (movement.sourceCount() > 1) {
            throw new BusinessException(ValidationCode.report_purchase_transaction_ambiguous_source);
        }
    }

    private static boolean sameAmount(BigDecimal first, BigDecimal second) {
        if (first == null) {
            return second == null;
        }

        return second != null && first.compareTo(second) == 0;
    }

    /**
     * Nhập kho giữ lượng gốc; điều chỉnh/điều chuyển dùng độ lớn rồi mới áp dấu nghiệp vụ.
     */
    private static BigDecimal reportQuantity(PurchaseTransactionMovement line) {
        return TransactionType.GR.getValue().equals(line.transaction())
                ? line.quantity()
                : line.quantity().abs();
    }

    /**
     * Vế xuất/điều chỉnh giảm mang dấu âm; phiếu đảo đổi dấu thêm một lần.
     */
    private static int reportSign(PurchaseTransactionMovement line) {
        boolean decrease = TransactionType.ADJ_OUT.getValue().equals(line.transaction())
                || TransferType.SOURCE.name().equals(line.movementDirection());
        int sign = decrease ? -1 : 1;

        return line.reversal() ? -sign : sign;
    }

    public record ValuedMovement(
            PurchaseTransactionMovement source,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal amount
    ) {
    }

    private record ValuationKey(String documentCode, Long transactionId, String direction) {
    }
}
