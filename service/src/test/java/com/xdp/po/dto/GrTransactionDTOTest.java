package com.xdp.po.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class GrTransactionDTOTest {

    @Test
    void inventoryProjectionIncludesDiscountFields() {
        GrTransactionDTO transaction = new GrTransactionDTO(
                1L, "GRT-1", 2L, "GR-1", "PR-1",
                3L, "POT-1", "PO-1",
                4L, "Item", 5L, 6L, 7L,
                "GOI", null, BigDecimal.ONE, new BigDecimal("27000"),
                new BigDecimal("7.407407407407"), new BigDecimal("2000"), new BigDecimal("25000"),
                new BigDecimal("25000"), null,
                8L, Instant.EPOCH, "creator", Instant.EPOCH,
                "updater", 0L, 1, "DV_VAT8_1", new BigDecimal("8"),
                new BigDecimal("2000"), new BigDecimal("27000")
        );

        assertThat(transaction.getDiscountPercent()).isEqualByComparingTo("7.407407407407");
        assertThat(transaction.getDiscount()).isEqualByComparingTo("2000");
        assertThat(transaction.getFinalUnitCost()).isEqualByComparingTo("25000");
    }
}
