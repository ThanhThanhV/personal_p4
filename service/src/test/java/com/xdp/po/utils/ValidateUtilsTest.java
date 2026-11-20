package com.xdp.po.utils;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ValidateUtilsTest {

    @ParameterizedTest
    @ValueSource(strings = {"PO.001", "001.02", "A.B_C-1"})
    void legacyCategoryAcceptsDottedCodes(String code) {
        assertThat(ValidateUtils.isValidCode(code)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "A B", "A/B", "Á.01", "A\tB"})
    void legacyCategoryStillRejectsInvalidCodes(String code) {
        assertThat(ValidateUtils.isValidCode(code)).isFalse();
    }
}
