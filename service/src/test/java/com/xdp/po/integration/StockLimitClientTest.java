package com.xdp.po.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.StockLimitResult;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class StockLimitClientTest {
    @Test
    void mapsInventoryBlockAndKeepsTenantAndDecimals() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StockLimitClient client = client(builder);
        server.expect(requestTo("https://inv.test/stock-limit/validate-max"))
                .andExpect(header("cid", "137")).andExpect(header("uid", "tester"))
                .andExpect(header("key", "test-key"))
                .andExpect(content().json("""
                        [{"itemCode":"A","siteCode":"S","warehouseCode":"W","unit":"EA","quantity":0.125}]
                        """))
                .andRespond(withSuccess("""
                        {"code":"0","data":{"mode":"BLOCK","blocked":true,"violations":[
                          {"itemCode":"A","siteCode":"S","warehouseCode":"W","unit":"EA",
                           "onHand":100.125,"threshold":100,"limit":"MAX","message":"Reached Max"}]}}
                        """, MediaType.APPLICATION_JSON));
        StockLimitResult result = client.maximum(RequestContext.of(137L, "tester"),
                List.of(GrTransactionDTO.builder().itemCode("A").siteCode("S").warehouseCode("W")
                        .unit("EA").quantity(new BigDecimal("0.125")).build()));
        assertThat(result.blocked()).isTrue();
        assertThat(result.violations().getFirst().onHand()).isEqualByComparingTo("100.125");
        assertThatThrownBy(result::requireAllowed).isInstanceOf(BusinessException.class).hasMessageContaining("Max");
        server.verify();
    }

    @Test
    void upstreamFailureCannotPassMaximumCheck() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        StockLimitClient client = client(builder);
        server.expect(requestTo("https://inv.test/stock-limit/validate-max"))
                .andRespond(withSuccess("{\"code\":\"4003\",\"message\":\"Inventory unavailable\"}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> client.maximum(RequestContext.of(137L, "tester"), List.of()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("unavailable");
        server.verify();
    }

    private StockLimitClient client(RestClient.Builder builder) {
        StockLimitClient client = new StockLimitClient(builder.build(), new ObjectMapper(), new StaticMessageSource());
        ReflectionTestUtils.setField(client, "url", "https://inv.test");
        ReflectionTestUtils.setField(client, "key", "test-key");
        return client;
    }
}
