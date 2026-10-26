package com.xdp.po.service.external;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.config.JsonObjectConfig;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.InputStreamReader;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/** Kiểm tra contract HTTP dùng chung, độc lập với DTO hoặc quy tắc của bất kỳ báo cáo nào. */
class AbstractExternalApiClientTest {

    private static final ParameterizedTypeReference<List<String>> STRINGS = new ParameterizedTypeReference<>() {
    };

    private MockRestServiceServer server;
    private AbstractExternalApiClient client;
    private ResourceBundleMessageSource messages;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        messages = new ResourceBundleMessageSource();
        messages.setBasename("language/message");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        client = new AbstractExternalApiClient(builder.build(), new JsonObjectConfig().objectMapper(), messages) {
        };
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void cleanup() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void forwardsContextAndMapsNestedGenericDataThroughAnInheritedClient() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("lo"));
        server.expect(requestTo("https://remote.example/api/lookup?type=all"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("cid", "137"))
                .andExpect(header("uid", "report-user"))
                .andExpect(header("key", "test-key"))
                .andExpect(header("Accept-Language", "lo"))
                .andExpect(jsonPath("$.codes[0]").value("A"))
                .andRespond(withSuccess("""
                        {"code":"0","data":{"items":[{"code":"A","quantity":2}]}}
                        """, MediaType.APPLICATION_JSON));

        Map<String, List<RemoteItem>> result = call(HttpMethod.POST, Map.of("codes", List.of("A")),
                new ParameterizedTypeReference<>() {
                });

        assertThat(result.get("items")).containsExactly(new RemoteItem("A", 2));
        server.verify();
    }

    @Test
    void acceptsEmptyListsAndDefaultsTheRequesterToSystem() {
        server.expect(anything()).andExpect(header("uid", "system"))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":[]}", MediaType.APPLICATION_JSON));

        RequestContext internalContext = RequestContext.builder().companyId(137L).build();
        assertThat(client.fetch(internalContext, "Other-Service", "https://remote.example/api",
                "test-key", "/lookup", HttpMethod.GET, null, STRINGS)).isEmpty();
        server.verify();
    }

    @Test
    void voidCommandsAllowMissingDataButStillRejectBusinessFailures() {
        server.expect(anything()).andRespond(withSuccess("{\"code\":\"0\"}", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess("""
                {"code":"REMOTE-409","message":"Chứng từ đã đóng"}
                """, MediaType.APPLICATION_JSON));
        ParameterizedTypeReference<Void> noData = new ParameterizedTypeReference<>() {
        };

        assertThat(call(HttpMethod.POST, Map.of("code", "A"), noData)).isNull();
        assertThatThrownBy(() -> call(HttpMethod.POST, Map.of("code", "B"), noData))
                .isInstanceOfSatisfying(BusinessException.class,
                        failure -> assertThat(failure.getCode()).isEqualTo("REMOTE-409"));
        server.verify();
    }

    @Test
    void preservesBusinessErrorsBeforeMappingDataThatHasAnotherShape() {
        server.expect(anything()).andRespond(withSuccess("""
                {"code":"REMOTE-VALIDATION","title":"invalid_request","message":"Công ty không hợp lệ","data":{"field":"cid"}}
                """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertThat(failure.getCode()).isEqualTo("REMOTE-VALIDATION");
                    assertThat(failure.getTitle()).isEqualTo("invalid_request");
                    assertThat(failure.getMessage()).contains("[Other-Service]", "GET /lookup", "Công ty không hợp lệ");
                });
        server.verify();
    }

    @Test
    void preservesErrorEnvelopesWithHttpFailures() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON).body("""
                        {"code":"REMOTE-400","title":"invalid_request","message":"Mã không tồn tại"}
                        """));

        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertThat(failure.getCode()).isEqualTo("REMOTE-400");
                    assertThat(failure.getMessage()).contains("[Other-Service]", "GET /lookup", "Mã không tồn tại");
                    assertThat(failure.getCause()).isNotNull();
                });
        server.verify();
    }

    @Test
    void httpFailureWithoutAnEnvelopeKeepsSourceAndStatusWithoutLeakingHtml() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.TEXT_HTML).body("<html>private gateway diagnostic</html>"));

        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertCommonFailure(failure);
                    assertThat(localized(failure)).contains("[Other-Service]", "GET /lookup", "HTTP 503")
                            .doesNotContain("private gateway", "<html>");
                    assertThat(failure.getCause()).isNotNull();
                });
        server.verify();
    }

    @Test
    void connectionFailuresKeepTheEndpointAndLocalizedReasonInThreeLanguages() {
        for (String language : List.of("en", "vi", "lo")) {
            server.expect(anything()).andRespond(withException(new SocketTimeoutException("private connection URL")));
        }

        for (String language : List.of("en", "vi", "lo")) {
            LocaleContextHolder.setLocale(Locale.forLanguageTag(language));
            assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                    .isInstanceOfSatisfying(BusinessException.class, failure -> {
                        assertCommonFailure(failure);
                        assertThat(localized(failure)).contains("[Other-Service]", "GET /lookup", "SocketTimeoutException")
                                .doesNotContain("private connection URL", "common.validate", "report.");
                    });
        }
        server.verify();
    }

    @Test
    void missingDataForAQueryUsesTheSharedValidationCode() {
        server.expect(anything()).andRespond(withSuccess("{\"code\":\"0\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertCommonFailure(failure);
                    assertThat(localized(failure)).contains("[Other-Service]", "GET /lookup", "data field");
                });
        server.verify();
    }

    @Test
    void malformedSuccessfulDataReportsItsSourceAndFormatFailure() {
        server.expect(anything()).andRespond(withSuccess("{\"code\":\"0\",\"data\":{}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertCommonFailure(failure);
                    assertThat(localized(failure)).contains("[Other-Service]", "expected format");
                    assertThat(failure.getCause()).isNotNull();
                });
        server.verify();
    }

    @Test
    void emptyResponsesAndMalformedJsonDoNotBecomeSuccessfulEmptyQueries() {
        server.expect(anything()).andRespond(withSuccess("", MediaType.APPLICATION_JSON));
        server.expect(anything()).andRespond(withSuccess("broken-json", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class,
                        failure -> assertThat(localized(failure)).contains("empty response"));
        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class,
                        failure -> assertThat(localized(failure)).contains("expected format"));
        server.verify();
    }

    @Test
    void upstreamErrorsWithoutACodeKeepTheirMessageAndUseTheSharedCode() {
        server.expect(anything()).andRespond(withSuccess("{\"message\":\"Đã khóa kỳ\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> call(HttpMethod.GET, null, STRINGS))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertThat(failure.getCode()).isEqualTo(ValidationCode.data_error_when_call_service.getCode());
                    assertThat(failure.getMessage()).contains("[Other-Service]", "Đã khóa kỳ");
                });
        server.verify();
    }

    @Test
    void sharedMessageKeysHaveTranslationsAndKeepTheExistingTwoArgumentContract() throws Exception {
        for (String suffix : List.of("", "_vi", "_lo")) {
            Properties bundle = new Properties();
            try (InputStreamReader reader = new InputStreamReader(getClass().getResourceAsStream(
                    "/language/message" + suffix + ".properties"), StandardCharsets.UTF_8)) {
                bundle.load(reader);
            }
            Set<String> keys = bundle.stringPropertyNames().stream()
                    .filter(key -> key.startsWith("common.validate.external_service."))
                    .collect(java.util.stream.Collectors.toSet());
            assertThat(keys).hasSize(7);
            for (String key : keys) {
                assertThat(bundle.getProperty(key)).isNotBlank();
            }
        }

        assertThat(messages.getMessage(ValidationCode.data_error_when_call_service.getMsg(),
                new Object[]{"[MD-Service]", "Lỗi sinh mã"}, Locale.forLanguageTag("vi")))
                .isEqualTo("[MD-Service]: Lỗi sinh mã");
    }

    private <T> T call(HttpMethod method, Object body, ParameterizedTypeReference<T> type) {
        return client.fetch(RequestContext.of(137L, "report-user"), "Other-Service", "https://remote.example/api/",
                "test-key", "/lookup?type=all", method, body, type);
    }

    private String localized(BusinessException failure) {
        return messages.getMessage(failure.getMessage(), failure.getArgs(), LocaleContextHolder.getLocale());
    }

    private void assertCommonFailure(BusinessException failure) {
        assertThat(failure.getCode()).isEqualTo(ValidationCode.data_error_when_call_service.getCode());
        assertThat(failure.getMessage()).isEqualTo("common.validate.external_service.error");
    }

    private record RemoteItem(String code, int quantity) {
    }
}
