package com.xdp.po.report.purchase_transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BaseState;
import com.xdp.lib.utils.ResponseUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.lib.exceptions.GlobalExceptionHandler;
import com.xdp.po.config.JsonObjectConfig;
import com.xdp.po.report.purchase_transaction.client.PurchaseTransactionReportClient;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mockStatic;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PurchaseTransactionReportClientTest {
    private MockRestServiceServer server;
    private PurchaseTransactionReportClient client;
    private ResourceBundleMessageSource messages;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        messages = new ResourceBundleMessageSource();
        messages.setBasename("language/message");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        client = new PurchaseTransactionReportClient(builder.build(), new JsonObjectConfig().objectMapper(), messages);
        ReflectionTestUtils.setField(client, "inventoryUrl", "https://inventory.example");
        ReflectionTestUtils.setField(client, "inventoryKey", "test-key");
        ReflectionTestUtils.setField(client, "masterDataUrl", "https://md.example");
        ReflectionTestUtils.setField(client, "masterDataKey", "test-md-key");
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void sendsOneBatchWithTenantAndAcceptsEmptySuccessfulData() {
        server.expect(requestTo("https://inventory.example/report-support/purchase-transaction-movements"))
                .andExpect(method(HttpMethod.POST)).andExpect(header("cid", "137"))
                .andExpect(header("uid", "report-test")).andExpect(header("key", "test-key"))
                .andExpect(jsonPath("$.transactions[0]").value("GR"))
                .andExpect(jsonPath("$.itemIds").doesNotExist())
                .andExpect(jsonPath("$.vendorIds").doesNotExist())
                .andRespond(withSuccess("{\"code\":\"" + BaseState.ResponseCode.SUCCESS.getCode() + "\",\"data\":[]}", MediaType.APPLICATION_JSON));
        assertThat(client.movements(RequestContext.of(137L, "report-test"), request())).isEmpty();
        server.verify();
    }

    @Test
    void preservesInventoryErrorCodeAndMessageWithTheSourceEndpoint() {
        server.expect(anything()).andRespond(withSuccess("""
                {"code":"SCM-INV-4005","success":false,"title":"server_error","message":"database_error"}
                """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.movements(RequestContext.of(137L, "test"), request()))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertThat(failure.getCode()).isEqualTo("SCM-INV-4005");
                    assertThat(failure.getMessage()).contains(
                            "[scm-inv-service]", "POST /report-support/purchase-transaction-movements", "database_error"
                    );
                    assertThat(failure.getTitle()).isEqualTo("server_error");
                    // ResponseUtils thêm namespace của PO theo cơ chế chung; mã nguồn vẫn còn nguyên.
                    GlobalExceptionHandler handler = new GlobalExceptionHandler();
                    handler.setPrefix("SCM-PO");
                    handler.setSeparate("-");
                    try (MockedStatic<StaticContextAccessor> beans = mockStatic(StaticContextAccessor.class)) {
                        beans.when(() -> StaticContextAccessor.getBean(GlobalExceptionHandler.class)).thenReturn(handler);
                        BaseResponse<?> envelope = (BaseResponse<?>) ResponseUtils.handlerException(failure).getBody();
                        assertThat(envelope).isNotNull();
                        assertThat(envelope.getCode()).isEqualTo("SCM-PO-SCM-INV-4005");
                        assertThat(envelope.getMessage()).contains("[scm-inv-service]", "database_error");
                    }
                });
        server.verify();
    }

    @Test
    void preservesMasterDataErrorEnvelopeReturnedWithHttpFailure() {
        server.expect(requestTo("https://md.example/scm/vendor/list"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body("""
                        {"code":"MD-403","success":false,"title":"permission_denied","message":"Không có quyền xem nhà cung cấp"}
                        """));

        assertThatThrownBy(() -> client.vendors(RequestContext.of(137L, "test"), Set.of("NCC-A")))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertThat(failure.getCode()).isEqualTo("MD-403");
                    assertThat(failure.getMessage()).contains(
                            "[MD-Service]", "GET /scm/vendor/list", "Không có quyền xem nhà cung cấp"
                    );
                });
        server.verify();
    }

    @Test
    void unitLookupUsesTheSameMdEndpointAndKeepsCallerAndLanguage() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("lo"));
        server.expect(requestTo("https://md.example/unit/list?type=all&status=1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("cid", "137"))
                .andExpect(header("uid", "report-user"))
                .andExpect(header("Accept-Language", "lo"))
                .andExpect(header("key", "test-md-key"))
                .andRespond(withSuccess("""
                        {"code":"0","data":[{"code":"KG","name":"Kilogram"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.unitNames(RequestContext.of(137L, "report-user"))).containsEntry("KG", "Kilogram");
        server.verify();
    }

    @Test
    void unitLookupPreservesMdBusinessMessageInsteadOfTheSdkWrapper() {
        server.expect(requestTo("https://md.example/unit/list?type=all&status=1"))
                .andRespond(withSuccess("""
                        {"code":"MD-UNIT-001","success":false,"message":"Đơn vị của công ty chưa được cấu hình"}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.unitNames(RequestContext.of(137L, "test")))
                .isInstanceOfSatisfying(BusinessException.class, failure -> {
                    assertThat(failure.getCode()).isEqualTo("MD-UNIT-001");
                    assertThat(failure.getMessage()).contains(
                            "[MD-Service]", "GET /unit/list?type=all&status=1", "Đơn vị của công ty chưa được cấu hình"
                    );
                });
        server.verify();
    }

    @Test
    void vendorCatalogIsReadOnceAndFilteredAfterTheBatch() {
        assertThat(client.vendors(RequestContext.of(137L, "test"), Set.of())).isEmpty();
        server.expect(requestTo("https://md.example/scm/vendor/list"))
                .andRespond(withSuccess("""
                        {"code":"0","data":[{"code":"A","nameViPri":"Nhà cung cấp A"},{"code":"B","nameViPri":"Nhà cung cấp B"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.vendors(RequestContext.of(137L, "test"), Set.of("B")))
                .containsOnlyKeys("B");
        server.verify();
    }

    private PurchaseTransactionReportRequest request() {
        PurchaseTransactionReportRequest request = new PurchaseTransactionReportRequest();
        request.setFromDate(Instant.parse("2026-09-30T17:00:00Z"));
        request.setToDate(Instant.parse("2026-10-31T16:59:59Z"));
        request.setTransactions(List.of("GR"));
        request.setItemCodes(List.of("SPN001"));
        request.setItemIds(List.of(10L));
        request.setVendorIds(List.of(20L));
        request.setItemKeyword("");
        return request;
    }
}
