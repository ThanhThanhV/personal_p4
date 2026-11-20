package com.xdp.po.integration.fm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.fm.sdk.api.SharedFmSupportAPI;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class FmClosureConfigClientTest {
    final RequestContext context = RequestContext.of(137L, "tester");
    final RestClient.Builder builder = RestClient.builder();
    final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    final SharedFmSupportAPI support = mock(SharedFmSupportAPI.class);

    FmClosureConfigClient client() {
        support.fmServiceURL = "https://fm.test";
        support.fmServiceKey = "test-key";
        StaticMessageSource messages = new StaticMessageSource();
        messages.setUseCodeAsDefaultMessage(true);
        return new FmClosureConfigClient(builder.build(), new ObjectMapper(), messages, support);
    }

    @ParameterizedTest
    @ValueSource(strings = {"true", "false"})
    void explicitValidBooleanConfigurationIsRequired(String value) {
        FmClosureConfigClient client = client();
        server.expect(requestTo("https://fm.test/support/check-config-fm/scm-po-service"))
                .andExpect(header("cid", "137")).andExpect(header("uid", "tester"))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":" + value + "}", MediaType.APPLICATION_JSON));
        assertEquals(Boolean.parseBoolean(value), client.isEnabled(context, "scm-po-service"));
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "{}", "{\"code\":\"0\",\"data\":null}",
            "{\"code\":\"FM-ERROR\",\"message\":\"Configuration failed\",\"data\":false}"})
    void missingOrErrorEnvelopeMustNeverDisableBudget(String body) {
        FmClosureConfigClient client = client();
        server.expect(anything()).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> client.isEnabled(context, "scm-po-service"));
        server.verify();
    }
}
