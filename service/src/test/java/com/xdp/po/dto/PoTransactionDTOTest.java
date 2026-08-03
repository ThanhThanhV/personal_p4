package com.xdp.po.dto;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.config.ToleranceConfigDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PoTransactionDTOTest {

    @Test
    void forceHeaderToleranceReplacesExistingTransactionTolerance() {
        PoHeaderDTO header = PoHeaderDTO.builder()
                .toleranceType("limited")
                .toleranceRate(new BigDecimal("20"))
                .receivingToleranceChanged(true)
                .build();
        PoTransactionDTO transaction = transactionWithTolerance("over_delivery", "5");
        PoTransactionDTO request = transactionWithTolerance("over_delivery", "15");

        transaction.update(RequestContext.of(1L, "tester"), header, request);

        ToleranceConfigDTO tolerance = transaction.getReceivingTolerance();
        assertThat(tolerance.getType()).isEqualTo("limited");
        assertThat(tolerance.getRate()).isEqualByComparingTo("20");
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
