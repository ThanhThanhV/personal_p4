package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.integration.InvRefClient;
import com.xdp.po.dto.GrInventoryProgressDTO;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class InvRefClientProgressTest {
    final RestClient.Builder builder = RestClient.builder();
    final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    final RequestContext context = RequestContext.of(137L, "tester");

    InvRefClient client() {
        StaticMessageSource messages = new StaticMessageSource();
        messages.setUseCodeAsDefaultMessage(true);
        return new InvRefClient(builder, "https://inventory.test", "test-key", new ObjectMapper(), messages);
    }

    @Test
    void receiptQuantitiesAndLongIdsNeverRoundTripThroughDouble() {
        InvRefClient client = client();
        server.expect(requestTo("https://inventory.test/gr-po/GR-1/inventory-progress"))
                .andExpect(header("cid", "137")).andRespond(withSuccess("""
                        {"code":"0","data":[{"sourceTransId":3812515317493760123,"unit":"EA","status":1,
                          "quantity":9999999999999.123456}]}
                        """, MediaType.APPLICATION_JSON));
        List<GrInventoryProgressDTO.Line> result = client.inventoryProgress(context, "GR-1");
        assertEquals(3812515317493760123L, result.getFirst().sourceTransId());
        assertEquals(0, new BigDecimal("9999999999999.123456").compareTo(result.getFirst().quantity()));
        server.verify();
    }

    @Test
    void failedSnapshotCannotBecomeEmptyOrHideItsSourceError() {
        InvRefClient client = client();
        server.expect(anything()).andRespond(withSuccess("""
                {"code":"INV-ERROR","message":"Receipt snapshot unavailable","data":"invalid quantity"}
                """, MediaType.APPLICATION_JSON));
        BusinessException failure =
                assertThrows(BusinessException.class, () -> client.inventoryProgress(context, "GR-1"));
        assertEquals("INV-ERROR", failure.getCode());
        server.verify();
    }
}
