package com.xdp.po.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.support.StaticMessageSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class InvRefClientMigrationTest {
    @BeforeEach
    void selectVietnamese() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("vi"));
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"code\":\"1\",\"message\":\"failed\"}", "{\"code\":\"0\",\"data\":null}", "{}",
            "{\"code\":\"0\",\"data\":{}}"})
    void badEnvelopeBlocksRollback(String body) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InvRefClient client = new InvRefClient(builder, "https://inventory.test", "test-key",
                new ObjectMapper(), new StaticMessageSource());
        server.expect(requestTo("https://inventory.test/inv-header/codes/existing"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.findExistingInvCodes(137L, Set.of("GR-1")))
                .isInstanceOf(IllegalStateException.class);
        server.verify();
    }

    @Test
    void validEmptyResponseIsRequiredToAllowRollback() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InvRefClient client = new InvRefClient(builder, "https://inventory.test", "test-key",
                new ObjectMapper(), new StaticMessageSource());
        server.expect(requestTo("https://inventory.test/inv-header/codes/existing"))
                .andExpect(header("cid", "137")).andExpect(header("key", "test-key"))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":[]}", MediaType.APPLICATION_JSON));
        assertThat(client.findExistingInvCodes(137L, Set.of("GR-1"))).isEmpty();
        server.verify();
    }

    @Test
    void missingConfigurationBlocksRollback() {
        InvRefClient client = new InvRefClient(RestClient.builder(), "", "test-key",
                new ObjectMapper(), new StaticMessageSource());
        assertThatThrownBy(() -> client.findExistingInvCodes(137L, Set.of("GR-1")))
                .hasMessageContaining("Chưa cấu hình");
    }
}
