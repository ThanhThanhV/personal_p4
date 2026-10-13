package com.xdp.po.service;

import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ItemUsageMessageContractTest {

    @Test
    void allUsageFailuresHaveGroupedKeysAndTranslationsInThreeLanguages() throws Exception {
        Properties english = messages("message.properties");
        List<ValidationCode> codes = List.of(ValidationCode.item_usage_invalid_request,
                ValidationCode.item_usage_items_not_found, ValidationCode.item_usage_resolve_failed,
                ValidationCode.item_usage_query_failed, ValidationCode.item_usage_response_invalid);
        for (String file : List.of("message.properties", "message_vi.properties", "message_lo.properties")) {
            Properties localized = messages(file);
            for (ValidationCode code : codes) {
                String key = code.getMsg();
                assertThat(key).startsWith("item.validate.usage.").isEqualTo(key.toLowerCase(Locale.ROOT));
                assertThat(localized.getProperty(key)).isNotBlank();
                assertThat(placeholders(localized.getProperty(key)))
                        .containsExactlyInAnyOrderElementsOf(placeholders(english.getProperty(key)));
                assertThat(new MessageFormat(localized.getProperty(key), Locale.ROOT)
                        .format(new Object[]{"ITEM-01, ITEM-02"})).doesNotContain("{0}");
                if (!file.equals("message.properties")) {
                    assertThat(localized.getProperty(key)).isNotEqualTo(english.getProperty(key));
                }
                if (file.equals("message_lo.properties")) {
                    assertThat(localized.getProperty(key).codePoints().anyMatch(point -> point >= 0x0e80 && point <= 0x0eff))
                            .as("Lao translation of " + key).isTrue();
                }
            }
        }
    }

    private static List<String> placeholders(String template) {
        return java.util.regex.Pattern.compile("\\{\\d+}").matcher(template).results()
                .map(java.util.regex.MatchResult::group).distinct().toList();
    }

    private static Properties messages(String file) throws Exception {
        Properties result = new Properties();
        try (InputStream input = ItemUsageMessageContractTest.class.getResourceAsStream("/language/" + file)) {
            assertThat(input).isNotNull();
            result.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return result;
    }
}
