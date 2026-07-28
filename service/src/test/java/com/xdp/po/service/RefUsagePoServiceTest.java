package com.xdp.po.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RefUsagePoServiceTest {

    @Test
    void normalizeNullableTextRemovesEmbeddedNullBytes() {
        assertThat(RefUsagePoService.normalizeNullableText("PO\0-001\0"))
                .isEqualTo("PO-001");
    }

    @Test
    void normalizeNullableTextKeepsNullAndCleanValues() {
        assertThat(RefUsagePoService.normalizeNullableText(null)).isNull();
        assertThat(RefUsagePoService.normalizeNullableText("PO-001"))
                .isEqualTo("PO-001");
    }

    @Test
    void normalizeNullableTextConvertsEmptyValuesToNull() {
        assertThat(RefUsagePoService.normalizeNullableText("")).isNull();
        assertThat(RefUsagePoService.normalizeNullableText("   ")).isNull();
        assertThat(RefUsagePoService.normalizeNullableText("\0\0")).isNull();
    }

    @Test
    void toVisibleLogValueEscapesControlCharacters() {
        assertThat(RefUsagePoService.toVisibleLogValue("PO\0-001\n"))
                .isEqualTo("\"PO\\u0000-001\\u000A\"");
        assertThat(RefUsagePoService.toVisibleLogValue(null))
                .isEqualTo("<null>");
    }
}
