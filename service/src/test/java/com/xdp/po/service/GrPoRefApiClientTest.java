package com.xdp.po.service;

import com.xdp.lib.dto.PageResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.scm_po.sdk.api.SharedGrHeaderAPI;
import com.xdp.scm_po.sdk.api.SharedGrTransactionAPI;
import com.xdp.scm_po.sdk.api.SharedRefUsagePoAPI;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Kiem tra HTTP/JSON SDK that voi transport gia lap, khong goi PO runtime. */
class GrPoRefApiClientTest {

    private static final String BASE_URL = "https://po.test";
    private final RequestContext context = RequestContext.of(137L, "tester");

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines", "usages", "bound", "headers"})
    void loiHttpKhongDuocBienThanhDanhSachRong(String endpoint) {
        Fixture fixture = fixture(endpoint);
        fixture.server().expect(requestTo(fixture.url()))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"code\":\"503\",\"message\":\"PO unavailable\"}"));

        assertThatThrownBy(fixture.call()::get)
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("PO unavailable");
        fixture.server().verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines", "usages", "bound", "headers"})
    void envelopeLoiHttp200VanPhaiBaoLoi(String endpoint) {
        Fixture fixture = fixture(endpoint);
        fixture.server().expect(requestTo(fixture.url()))
                .andRespond(withSuccess("{\"code\":\"4003\",\"message\":\"Invalid reference\"}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(fixture.call()::get)
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Invalid reference");
        fixture.server().verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines", "usages", "bound", "headers"})
    void responseSaiKieuKhongDuocBienThanhDanhSachRong(String endpoint) {
        Fixture fixture = fixture(endpoint);
        fixture.server().expect(requestTo(fixture.url()))
                .andRespond(withSuccess("bound".equals(endpoint)
                        ? "{\"code\":\"0\",\"data\":[]}"
                        : "{\"code\":\"0\",\"data\":{\"content\":[]}}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(fixture.call()::get).isInstanceOf(BusinessException.class);
        fixture.server().verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines", "usages"})
    void khongCoDuLieuHopLeVanTraRongVaGuiDungTenant(String endpoint) {
        Fixture fixture = fixture(endpoint);
        fixture.server().expect(requestTo(fixture.url()))
                .andExpect(header("cid", "137"))
                .andExpect(header("uid", "tester"))
                .andExpect(header("key", "test-key"))
                .andExpect(method(Set.of("refs", "bound").contains(endpoint) ? HttpMethod.GET : HttpMethod.POST))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":[]}", MediaType.APPLICATION_JSON));

        assertThat(fixture.call().get()).isEmpty();
        fixture.server().verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines", "usages", "bound", "headers"})
    void responseCoDuLieuDuocMapQuaSdk(String endpoint) {
        Fixture fixture = fixture(endpoint);
        String row = "usages".equals(endpoint)
                ? "{\"sourceTransId\":10,\"quantity\":6,\"unit\":\"EA\"}"
                : "{\"code\":\"GR-1\",\"syncAuto\":false,\"inventorySynced\":true}";
        String data = "bound".equals(endpoint) ? row : "[" + row + "]";
        fixture.server().expect(requestTo(fixture.url()))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":" + data + "}", MediaType.APPLICATION_JSON));

        assertThat(fixture.call().get()).singleElement().satisfies(result -> {
            if ("usages".equals(endpoint)) {
                assertThat(result).hasFieldOrPropertyWithValue("sourceTransId", 10L);
            } else {
                assertThat(result).hasFieldOrPropertyWithValue("code", "GR-1");
            }
        });
        fixture.server().verify();
    }

    @Test
    void strictGRGocKhongTonTaiTraLoiThayViMoScope() {
        Fixture fixture = fixture("bound");
        fixture.server().expect(requestTo(fixture.url()))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":null}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(fixture.call()::get).isInstanceOf(BusinessException.class);
        fixture.server().verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines"})
    void trangNativeGuiDungSnapshotTenantVaGiuTotal(String endpoint) {
        PagedFixture fixture = pagedFixture(endpoint);
        String row = "refs".equals(endpoint)
                ? "{\"id\":1,\"code\":\"GR-1\"}"
                : "{\"source\":{\"id\":11,\"headerCode\":\"GR-1\"},\"usedQuantity\":6,"
                    + "\"draftQuantity\":3,\"availableQuantity\":1}";
        fixture.server().expect(requestTo(fixture.url()))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("cid", "137"))
                .andExpect(header("uid", "tester"))
                .andExpect(content().json("{\"receiptCode\":\"INV-1\",\"grCode\":\"GR-1\","
                        + "\"reservedCodes\":[\"GR-2\"],\"drafts\":[]}"))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":{\"page\":2,\"pageSize\":1,"
                        + "\"total\":10,\"content\":[" + row + "]}}", MediaType.APPLICATION_JSON));
        PageResponse<?> result = fixture.call().get();
        assertThat(result.getTotal()).isEqualTo(10);
        assertThat(result.getContent()).hasSize(1);
        if ("lines".equals(endpoint)) {
            assertThat((com.xdp.scm_po.sdk.dto.GrInvLineDTO) result.getContent().getFirst())
                    .satisfies(line -> assertThat(line.availableQuantity()).isEqualByComparingTo("1"));
        }
        fixture.server().verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines"})
    void trangNativeKhongNuotLoiHoacResponseThieuEnvelope(String endpoint) {
        for (String body : List.of("{\"code\":\"4003\",\"message\":\"Invalid reference\"}",
                "{\"data\":{\"content\":[]}}", "{\"code\":\"0\",\"data\":{}}")) {
            PagedFixture fixture = pagedFixture(endpoint);
            fixture.server().expect(requestTo(fixture.url())).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
            assertThatThrownBy(fixture.call()::get).isInstanceOf(BusinessException.class);
            fixture.server().verify();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"refs", "lines"})
    void trangNativeThanhCongKhongCoNguonTraContentRong(String endpoint) {
        PagedFixture fixture = pagedFixture(endpoint);
        fixture.server().expect(requestTo(fixture.url())).andRespond(withSuccess(
                "{\"code\":\"0\",\"data\":{\"content\":[],\"total\":0,\"page\":2,\"pageSize\":1}}",
                MediaType.APPLICATION_JSON));
        assertThat(fixture.call().get().getContent()).isEmpty();
        fixture.server().verify();
    }

    private PagedFixture pagedFixture(String endpoint) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GrInvRefSearch search = new GrInvRefSearch();
        search.setReceiptCode("INV-1");
        search.setGrCode("GR-1");
        search.setReservedCodes(Set.of("GR-2"));
        Object api;
        Supplier<PageResponse<?>> call;
        if ("refs".equals(endpoint)) {
            SharedGrHeaderAPI headers = new SharedGrHeaderAPI(builder.build());
            api = headers;
            call = () -> headers.inventoryReferencePage(context, search, 2, 1);
        } else {
            SharedGrTransactionAPI lines = new SharedGrTransactionAPI(builder.build());
            api = lines;
            call = () -> lines.inventoryLinePage(context, search, 2, 1);
        }
        ReflectionTestUtils.setField(api, "scmPoServiceURL", BASE_URL);
        ReflectionTestUtils.setField(api, "scmPoServiceKey", "test-key");
        return new PagedFixture(server, BASE_URL + "/gr-inv-ref/" + endpoint + "?page=2&size=1", call);
    }

    private record PagedFixture(MockRestServiceServer server, String url, Supplier<PageResponse<?>> call) {
    }

    private Fixture fixture(String endpoint) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        RestClient client = builder.build();
        Object api;
        String path;
        Supplier<List<?>> call;
        switch (endpoint) {
            case "refs" -> {
                SharedGrHeaderAPI headers = new SharedGrHeaderAPI(client);
                api = headers;
                path = "/gr-header/inventory-refs?keyword=&siteId=-1&page=0&size=200";
                call = () -> headers.inventoryReferences(context, null, null, 0, 200);
            }
            case "lines" -> {
                SharedGrTransactionAPI transactions = new SharedGrTransactionAPI(client);
                api = transactions;
                path = "/gr-transaction/inventory-lines";
                call = () -> transactions.inventoryLines(context, Set.of("GR-1"));
            }
            case "usages" -> {
                SharedRefUsagePoAPI usages = new SharedRefUsagePoAPI(client);
                api = usages;
                path = "/ref-usage/inventory-usages";
                call = () -> usages.inventoryUsages(context, Set.of("GR-1"));
            }
            case "headers" -> {
                SharedGrHeaderAPI headers = new SharedGrHeaderAPI(client);
                api = headers;
                path = "/gr-header/get-by-codes";
                call = () -> headers.getByCodes(context, Set.of("GR-1"), true);
            }
            case "bound" -> {
                SharedGrHeaderAPI headers = new SharedGrHeaderAPI(client);
                api = headers;
                path = "/gr-header/get-by-code/GR-1";
                call = () -> List.of(headers.getByCode(context, "GR-1", true));
            }
            default -> throw new IllegalArgumentException(endpoint);
        }
        ReflectionTestUtils.setField(api, "scmPoServiceURL", BASE_URL);
        ReflectionTestUtils.setField(api, "scmPoServiceKey", "test-key");
        return new Fixture(server, BASE_URL + path, call);
    }

    private record Fixture(MockRestServiceServer server, String url, Supplier<List<?>> call) {
    }
}
