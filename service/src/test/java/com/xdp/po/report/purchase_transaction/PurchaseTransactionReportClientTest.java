package com.xdp.po.report.purchase_transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BaseState;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.report.purchase_transaction.client.PurchaseTransactionReportClient;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class PurchaseTransactionReportClientTest {
    private MockRestServiceServer server;
    private PurchaseTransactionReportClient client;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new PurchaseTransactionReportClient(builder.build(), mock(UnitSharedService.class));
        ReflectionTestUtils.setField(client, "inventoryUrl", "https://inventory.example");
        ReflectionTestUtils.setField(client, "inventoryKey", "test-key");
    }

    @Test
    void sendsOneBatchWithTenantAndAcceptsEmptySuccessfulData() {
        server.expect(requestTo("https://inventory.example/report-support/purchase-transaction-movements"))
                .andExpect(method(HttpMethod.POST)).andExpect(header("cid", "137"))
                .andExpect(header("uid", "report-test")).andExpect(header("key", "test-key"))
                .andExpect(jsonPath("$.transactions[0]").value("GR"))
                .andRespond(withSuccess("{\"code\":\"" + BaseState.ResponseCode.SUCCESS.getCode() + "\",\"data\":[]}", MediaType.APPLICATION_JSON));
        assertThat(client.movements(RequestContext.of(137L, "report-test"), request())).isEmpty();
        server.verify();
    }

    @Test
    void doesNotTreatMissingDataEnvelopeAsEmptyReport() {
        server.expect(anything()).andRespond(withSuccess("{\"message\":\"failed\"}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.movements(RequestContext.of(137L, "test"), request())).isInstanceOf(BusinessException.class);
        server.verify();
    }

    @Test
    void doesNotTreatUpstreamHttpFailureAsEmptyReport() {
        server.expect(anything()).andRespond(withServerError());
        assertThatThrownBy(() -> client.movements(RequestContext.of(137L, "test"), request())).isInstanceOf(BusinessException.class);
        server.verify();
    }

    @Test
    void rejectsErrorEnvelopeEvenWhenItContainsEmptyData() {
        server.expect(anything()).andRespond(withSuccess("{\"code\":\"ERROR\",\"data\":[]}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.movements(RequestContext.of(137L, "test"), request())).isInstanceOf(BusinessException.class);
        server.verify();
    }

    private PurchaseTransactionReportRequest request() {
        PurchaseTransactionReportRequest request = new PurchaseTransactionReportRequest();
        request.setFromDate(Instant.parse("2026-09-30T17:00:00Z"));
        request.setToDate(Instant.parse("2026-10-31T16:59:59Z"));
        request.setTransactions(List.of("GR"));
        request.setItemCodes(List.of("SPN001"));
        request.setItemKeyword("");
        return request;
    }
}
