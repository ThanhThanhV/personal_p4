package com.xdp.po.dto;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.config.ToleranceConfigDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PoTransactionDTOTest {

    @Test
    void forcedHeaderToleranceReplacesExistingTransactionTolerance() {
        PoHeaderDTO header = PoHeaderDTO.builder()
                .toleranceType("limited")
                .toleranceRate(new BigDecimal("20"))
                .receivingToleranceChanged(true)
                .build();
        PoTransactionDTO transaction = transactionWithTolerance("over_delivery", "5");

        transaction.applyReceivingToleranceFromHeader(header, true);

        ToleranceConfigDTO tolerance = transaction.getReceivingTolerance();
        assertThat(tolerance.getType()).isEqualTo("limited");
        assertThat(tolerance.getRate()).isNull();
        assertThat(tolerance.getMaxQuantity()).isEqualByComparingTo("100");
    }

    @Test
    void unchangedHeaderAllowsTransactionToleranceUpdate() {
        PoHeaderDTO header = PoHeaderDTO.builder()
                .toleranceType("limited")
                .toleranceRate(new BigDecimal("10"))
                .build();
        PoTransactionDTO transaction = transactionWithTolerance("limited", "5");
        PoTransactionDTO request = transactionWithTolerance("over_delivery", "15");

        transaction.update(RequestContext.of(1L, "tester"), header, request);

        ToleranceConfigDTO tolerance = transaction.getReceivingTolerance();
        assertThat(tolerance.getType()).isEqualTo("over_delivery");
        assertThat(tolerance.getRate()).isEqualByComparingTo("15");
        assertThat(tolerance.getMaxQuantity()).isEqualByComparingTo("115");
    }

    @Test
    void unlimitedToleranceClearsRateAndMaximumQuantity() {
        PoHeaderDTO header = PoHeaderDTO.builder()
                .toleranceType("unlimited")
                .toleranceRate(new BigDecimal("10"))
                .receivingToleranceChanged(true)
                .build();
        PoTransactionDTO transaction = transactionWithTolerance("over_delivery", "5");

        transaction.applyReceivingToleranceFromHeader(header, true);

        ToleranceConfigDTO tolerance = transaction.getReceivingTolerance();
        assertThat(tolerance.getType()).isEqualTo("unlimited");
        assertThat(tolerance.getRate()).isNull();
        assertThat(tolerance.getMaxQuantity()).isNull();
    }

    @Test
    void headerNormalizationClearsUnusedRate() {
        PoHeaderDTO header = PoHeaderDTO.builder()
                .toleranceType("limited")
                .toleranceRate(new BigDecimal("10"))
                .build();

        header.normalizeReceivingTolerance();

        assertThat(header.getToleranceRate()).isNull();
    }

    private PoTransactionDTO transactionWithTolerance(String type, String rate) {
        return PoTransactionDTO.builder()
                .quantity(new BigDecimal("100"))
                .data(Map.of(
                        "toleranceConfig", Map.of(
                                "type", type,
                                "rate", new BigDecimal(rate)
                        )
                ))
                .build();
    }
}
