package com.xdp.po.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AmountTransactionDTOTest {

    @Test
    void normalizesDiscountPercentBeforeCalculatingAndPersistingAmounts() {
        // Regression: scale 6 tung tao ra discount=1999.999890 va finalUnitCost=25000.000110.
        AmountTransactionDTO amount = amountWithPercent("7.4074074074074066");

        assertThat(amount.getDiscountPercent()).isEqualByComparingTo("7.407407407407");
        assertThat(amount.getDiscount()).isEqualByComparingTo("2000.000000");
        assertThat(amount.getFinalUnitCost()).isEqualByComparingTo("25000.000000");
        assertThat(amount.getTotalAmount()).isEqualByComparingTo("25000.000000");
        assertThat(amount.getTaxAmount()).isEqualByComparingTo("2000.000000");
        assertThat(amount.getTotalAmountAfterTax()).isEqualByComparingTo("27000.000000");
    }

    @Test
    void recalculatingWithPersistedScaleProducesTheSameAmounts() {
        // Mo phong vong FE save -> DB -> FE load -> save lai; ket qua khong duoc drift.
        AmountTransactionDTO firstCalculation = amountWithPercent("7.4074074074074066");
        AmountTransactionDTO recalculation = amountWithPercent(firstCalculation.getDiscountPercent().toPlainString());

        assertThat(recalculation.getDiscount()).isEqualByComparingTo(firstCalculation.getDiscount());
        assertThat(recalculation.getFinalUnitCost()).isEqualByComparingTo(firstCalculation.getFinalUnitCost());
        assertThat(recalculation.getTotalAmount()).isEqualByComparingTo(firstCalculation.getTotalAmount());
        assertThat(recalculation.getTaxAmount()).isEqualByComparingTo(firstCalculation.getTaxAmount());
        assertThat(recalculation.getTotalAmountAfterTax()).isEqualByComparingTo(firstCalculation.getTotalAmountAfterTax());
    }

    @Test
    void calculatesNormallyWhenDiscountIsNotProvided() {
        AmountTransactionDTO amount = AmountTransactionDTO.builder()
                .quantity(new BigDecimal("2"))
                .unitCost(new BigDecimal("27000"))
                .taxRate(new BigDecimal("8"))
                .build();

        assertThat(amount.getDiscountPercent()).isNull();
        assertThat(amount.getDiscount()).isEqualByComparingTo("0.000000");
        assertThat(amount.getFinalUnitCost()).isEqualByComparingTo("27000.000000");
        assertThat(amount.getTotalAmount()).isEqualByComparingTo("54000.000000");
        assertThat(amount.getTaxAmount()).isEqualByComparingTo("4320.000000");
        assertThat(amount.getTotalAmountAfterTax()).isEqualByComparingTo("58320.000000");
    }

    private AmountTransactionDTO amountWithPercent(String discountPercent) {
        return AmountTransactionDTO.builder()
                .quantity(BigDecimal.ONE)
                .unitCost(new BigDecimal("27000"))
                .discountPercent(new BigDecimal(discountPercent))
                .discount(new BigDecimal("2000"))
                .finalUnitCost(new BigDecimal("25000"))
                .taxRate(new BigDecimal("8"))
                .build();
    }
}
