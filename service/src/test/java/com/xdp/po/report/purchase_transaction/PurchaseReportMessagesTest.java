package com.xdp.po.report.purchase_transaction;

import org.junit.jupiter.api.Test;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;
import static org.assertj.core.api.Assertions.*;

class PurchaseReportMessagesTest {
    @Test
    void eachLocaleFileOwnsEveryReportMessageWithoutDependingOnEnglishFallback() throws Exception {
        Set<String> expected = messages("").stringPropertyNames().stream()
                .filter(key -> key.startsWith("report.purchase_transaction.") || key.startsWith("report.common."))
                .collect(Collectors.toSet());
        assertThat(expected).hasSize(11);
        for (String locale : List.of("_vi", "_lo")) {
            Properties translated = messages(locale);
            assertThat(translated.stringPropertyNames()).containsAll(expected);
            for (String key : expected) assertThat(translated.getProperty(key)).isNotBlank();
        }
    }

    private Properties messages(String suffix) throws Exception {
        Properties result = new Properties();
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream("language/message" + suffix + ".properties")) {
            assertThat(stream).isNotNull();
            result.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
        return result;
    }
}
