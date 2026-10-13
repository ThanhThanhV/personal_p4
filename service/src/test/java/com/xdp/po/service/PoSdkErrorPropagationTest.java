package com.xdp.po.service;

import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.scm_po.sdk.api.XDPAbstractApiClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Loi envelope phai duoc doc truoc data, khong bi loi mapping che mat. */
class PoSdkErrorPropagationTest {

    private static final String URL = "https://po.test/api";

    @ParameterizedTest
    @ValueSource(strings = {"object", "list", "map", "void"})
    void envelopeHttp200GiuCodeMessageDuDataSaiKieu(String kind) {
        Fixture fixture = fixture();
        fixture.server().expect(requestTo(URL)).andRespond(withSuccess(
                "{\"code\":\"PO-5700\",\"message\":\"Missing sync column\",\"data\":\"error detail\"}",
                MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> fixture.client().call(kind, true))
                .isInstanceOfSatisfying(BusinessException.class, error -> {
                    assertThat(error.getCode()).isEqualTo("PO-5700");
                    assertThat(error.getMessage()).isEqualTo("[SCM-PO] Missing sync column");
                });
        fixture.server().verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"object", "list", "map", "void"})
    void envelopeHttp400GiuCodeVaTitleKhiMessageRong(String kind) {
        Fixture fixture = fixture();
        fixture.server().expect(requestTo(URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":\"PO-5700\",\"message\":\"\",\"title\":\"Missing sync column\",\"data\":{}}"));

        assertThatThrownBy(() -> fixture.client().call(kind, true))
                .isInstanceOfSatisfying(BusinessException.class, error -> {
                    assertThat(error.getCode()).isEqualTo("PO-5700");
                    assertThat(error.getMessage()).isEqualTo("[SCM-PO] Missing sync column");
                });
        fixture.server().verify();
    }

    @Test
    void callerKhongStrictVanGiuFallbackVaResponse204HopLe() {
        Fixture fixture = fixture();
        fixture.server().expect(requestTo(URL)).andRespond(withSuccess(
                "{\"code\":\"PO-5700\",\"message\":\"Missing sync column\"}", MediaType.APPLICATION_JSON));
        fixture.server().expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NO_CONTENT));

        assertThat(fixture.client().call("list", false)).isEqualTo(List.of());
        fixture.client().call("void", true);
        fixture.server().verify();
    }

    @Test
    void dataThanhCongVanDungConverterCuaRestClient() {
        Fixture fixture = fixture();
        fixture.server().expect(requestTo(URL)).andRespond(withSuccess(
                "{\"code\":\"0\",\"data\":{\"value\":\"OK\"}}", MediaType.APPLICATION_JSON));

        assertThat(fixture.client().call("object", true)).isEqualTo(new Row("OK"));
        fixture.server().verify();
    }

    private Fixture fixture() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Fixture(server, new Client(builder.build()));
    }

    private record Fixture(MockRestServiceServer server, Client client) {
    }

    record Row(String value) {
    }

    private static class Client extends XDPAbstractApiClient {
        Client(RestClient client) {
            super(client);
        }

        Object call(String kind, boolean strict) {
            HttpHeaders headers = new HttpHeaders();
            return switch (kind) {
                case "object" -> exchange(URL, HttpMethod.GET, null, headers,
                        new ParameterizedTypeReference<BaseResponse<Row>>() { }, strict);
                case "list" -> exchangeList(URL, HttpMethod.GET, null, headers,
                        new ParameterizedTypeReference<BaseResponse<List<Row>>>() { }, strict);
                case "map" -> exchangeMap(URL, HttpMethod.GET, null, headers,
                        new ParameterizedTypeReference<BaseResponse<Map<String, Row>>>() { }, strict);
                case "void" -> {
                    exchange(URL, HttpMethod.PUT, null, headers);
                    yield null;
                }
                default -> throw new IllegalArgumentException(kind);
            };
        }
    }
}
