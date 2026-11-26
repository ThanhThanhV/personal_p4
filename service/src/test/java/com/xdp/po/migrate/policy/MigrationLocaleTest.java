package com.xdp.po.migrate.policy;

import com.xdp.lib.utils.MessageContext;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

class MigrationLocaleTest {
    @Test
    void migrationKeysAndPlaceholdersAreCompleteInEnglishVietnameseAndLao() throws Exception {
        Properties english = messages("");
        Set<String> keys = keys(english);
        assertThat(keys).hasSizeGreaterThanOrEqualTo(57);
        for (String language : new String[]{"vi", "lo"}) {
            Properties translated = messages("_" + language);
            assertThat(keys(translated)).as(language).isEqualTo(keys);
            for (String key : keys) {
                assertThat(translated.getProperty(key)).as(language + ":" + key).isNotBlank().isNotEqualTo(key);
                assertThat(arguments(translated.getProperty(key))).as(language + ":" + key)
                        .isEqualTo(arguments(english.getProperty(key)));
                assertThat(MessageContext.getMessage(key, Locale.forLanguageTag(language))).isNotEqualTo(key);
            }
        }
        assertThat(MessageContext.getMessage("migration.tenant.connection_invalid", Locale.ENGLISH))
                .contains("Tenant database");
        assertThat(MessageContext.getMessage("migration.tenant.connection_invalid", Locale.forLanguageTag("vi")))
                .contains("Đã chặn");
        assertThat(MessageContext.getMessage("migration.tenant.connection_invalid", Locale.forLanguageTag("lo")))
                .contains("ໄດ້ຢຸດ");
    }

    private Properties messages(String suffix) throws Exception {
        Properties result = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("language/message" + suffix + ".properties")) {
            assertThat(input).isNotNull();
            result.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return result;
    }

    private Set<String> keys(Properties properties) {
        return properties.stringPropertyNames().stream()
                .filter(key -> key.startsWith("migration.") || key.startsWith("company_backup."))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private Set<String> arguments(String value) {
        Matcher matcher = Pattern.compile("\\{(\\d+)}").matcher(value);
        Set<String> result = new TreeSet<>();
        while (matcher.find()) {
            result.add(matcher.group(1));
        }
        return result;
    }
}
