package com.xdp.po.report.purchase_transaction;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionMovement;
import com.xdp.po.report.purchase_transaction.service.PurchaseMovementValuation;
import com.xdp.po.report.purchase_transaction.service.PurchaseMovementValuation.ValuedMovement;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class PurchaseMovementValuationTest {
    @Test
    void allocatesSnapshotAcrossLotsAndPreservesExactTotalWithRecurringDecimals() {
        List<ValuedMovement> rows = PurchaseMovementValuation.value(List.of(
                movement(3L, "GR", false, "1", "100", "0", "KG", "A"),
                movement(1L, "GR", false, "1", "100", "0", "KG", "A"),
                movement(2L, "GR", false, "1", "100", "0", "KG", "A")));
        assertThat(rows).hasSize(3);
        assertThat(sum(rows)).isEqualByComparingTo("100");
        assertThat(rows).extracting(row -> row.source().movementId()).containsExactly(1L, 2L, 3L);
        assertThat(rows.getLast().amount()).isEqualByComparingTo(new BigDecimal("100").subtract(rows.getFirst().amount().multiply(new BigDecimal("2"))));
    }

    @Test
    void keepsZeroSnapshotAndOnlyFallsBackToQuantityTimesCostForNullSnapshot() {
        assertThat(sum(PurchaseMovementValuation.value(List.of(movement(1L, "GR", false, "2", "0", "50", "KG", "A")))))
                .isEqualByComparingTo("0");
        assertThat(sum(PurchaseMovementValuation.value(List.of(movement(1L, "GR", false, "2", null, "50", "KG", "A")))))
                .isEqualByComparingTo("100");
    }

    @Test
    void valueOnlyAdjustmentRecordsMoneyOnceAndLeavesUnitPriceEmpty() {
        List<ValuedMovement> rows = PurchaseMovementValuation.value(List.of(
                movement(1L, "ADJ-IN", false, "0", "22000", "100", "KG", "A"),
                movement(2L, "ADJ-IN", false, "0", "22000", "100", "KG", "A")));
        assertThat(sum(rows)).isEqualByComparingTo("22000");
        assertThat(rows).allMatch(row -> row.quantity().signum() == 0 && row.unitPrice() == null);
    }

    @Test
    void decreaseAndReversalHaveCorrectSigns() {
        assertThat(sum(PurchaseMovementValuation.value(List.of(movement(1L, "ADJ-OUT", false, "0", "15000", "0", "KG", "A")))))
                .isEqualByComparingTo("-15000");
        assertThat(sum(PurchaseMovementValuation.value(List.of(movement(1L, "ADJ-OUT", true, "0", "15000", "0", "KG", "A")))))
                .isEqualByComparingTo("15000");
        ValuedMovement receiptCancel = PurchaseMovementValuation.value(List.of(movement(1L, "GR", true, "2", "100", "0", "KG", "A"))).getFirst();
        assertThat(receiptCancel.quantity()).isEqualByComparingTo("-2");
        assertThat(receiptCancel.amount()).isEqualByComparingTo("-100");
        assertThat(receiptCancel.unitPrice()).isEqualByComparingTo("50");
    }

    @Test
    void signedInvoiceDecreaseSnapshotDoesNotGetItsSignReversedTwice() {
        assertThat(sum(PurchaseMovementValuation.value(List.of(movement(1L, "ADJ-OUT", false, "0", "-15000", "0", "KG", "A")))))
                .isEqualByComparingTo("-15000");
        ValuedMovement reversed = PurchaseMovementValuation.value(List.of(movement(1L, "ADJ-OUT", true, "-2", "-100", "50", "KG", "A"))).getFirst();
        assertThat(reversed.quantity()).isEqualByComparingTo("2");
        assertThat(reversed.amount()).isEqualByComparingTo("100");
        assertThat(reversed.unitPrice()).isEqualByComparingTo("50");
    }

    @Test
    void allocatesBeforeExcludingNonPurchaseLegsOfSameInventoryTransaction() {
        List<ValuedMovement> rows = PurchaseMovementValuation.value(List.of(
                movement(1L, "ADJ-IN", false, "2", "100", "0", "KG", "A"),
                movement(2L, "ADJ-IN", false, "3", "100", "0", "KG", null)));
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().amount()).isEqualByComparingTo("40");
    }

    @Test
    void rejectsMixedUnitsDuplicateMovementIdsAndInconsistentSnapshots() {
        PurchaseTransactionMovement first = movement(1L, "GR", false, "1", "100", "0", "KG", "A");
        assertThatThrownBy(() -> PurchaseMovementValuation.value(List.of(first, first))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PurchaseMovementValuation.value(List.of(first, movement(2L, "GR", false, "1", "100", "0", "BOX", "A"))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PurchaseMovementValuation.value(List.of(first, movement(2L, "GR", false, "1", "200", "0", "KG", "A"))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void refusesValueOnlyAllocationAcrossDifferentSourcesInsteadOfPickingOneSupplier() {
        assertThatThrownBy(() -> PurchaseMovementValuation.value(List.of(
                movement(1L, "ADJ-IN", false, "0", "100", "0", "KG", "A"),
                movement(2L, "ADJ-IN", false, "0", "100", "0", "KG", "B"))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void transferAllocatesFullSnapshotPerDirectionAndKeepsBalancedQuantityAndMoney() {
        List<ValuedMovement> rows = PurchaseMovementValuation.value(List.of(
                transfer(1L, "SOURCE", "2"), transfer(2L, "SOURCE", "3"),
                transfer(3L, "TARGET", "5")));
        assertThat(rows).hasSize(3);
        assertThat(sum(rows)).isEqualByComparingTo("0");
        assertThat(rows.stream().map(ValuedMovement::quantity).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("0");
        assertThat(rows).extracting(ValuedMovement::amount)
                .containsExactly(new BigDecimal("-40"), new BigDecimal("-60"), new BigDecimal("100"));
        assertThat(rows).allMatch(row -> row.unitPrice().compareTo(new BigDecimal("20")) == 0);
        assertThat(rows).allMatch(row -> "GL-TRANSFER".equals(row.source().glDocumentCode()));
    }

    @Test
    void transferRequiresExplicitDirectionAndDoesNotAcceptDirectionOnOtherTransactions() {
        assertThatThrownBy(() -> PurchaseMovementValuation.value(List.of(
                movement(1L, "TRANSFER", false, "1", "100", "0", "KG", "A"))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PurchaseMovementValuation.value(List.of(transfer(1L, "INVALID", "1"))))
                .isInstanceOf(BusinessException.class);
    }

    private PurchaseTransactionMovement transfer(Long id, String direction, String quantity) {
        return new PurchaseTransactionMovement(1L, id, Instant.parse("2026-10-14T00:00:00Z"),
                "TR-1", "TR-1", "TRANSFER", false, "A", 501L, 1, "ITEM-1", "Item", "LOT-" + id,
                null, "KG", new BigDecimal(quantity), new BigDecimal("20"), new BigDecimal("100"), "VND",
                "GL-TRANSFER", direction, "WH-1", "Warehouse 1", "WH-2", "Warehouse 2");
    }

    private BigDecimal sum(List<ValuedMovement> rows) {
        return rows.stream().map(ValuedMovement::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private PurchaseTransactionMovement movement(Long id, String type, boolean reversal, String quantity,
                                                 String amount, String cost, String unit, String source) {
        return new PurchaseTransactionMovement(1L, id, Instant.parse("2026-10-14T00:00:00Z"), "DOC", "PKT-1", type, reversal,
                source, source == null ? null : 501L, source == null ? 0 : 1, "ITEM-1", "Item", "LOT-" + id, null,
                unit, new BigDecimal(quantity), new BigDecimal(cost), amount == null ? null : new BigDecimal(amount), "VND");
    }
}
