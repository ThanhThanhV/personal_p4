package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.integration.InvRefClient;
import com.xdp.po.dto.GrInventoryProgressDTO;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class InvRefClientProgressTest {
    @Test
    void batchApprovedQuantitiesPreserveDecimalsAndEmptySources() {
        InvRefClient client = client();
        server.expect(requestTo("https://inventory.test/gr-po/inventory-approved-quantities"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("cid", "137"))
                .andExpect(content().json("[\"GR-1\",\"GR-2\"]"))
                .andRespond(withSuccess("""
                        {"code":"0","data":{"GR-1":[{"sourceTransId":3812515317493760123,
                        "unit":"KG","status":1,"quantity":999999999.12345678}],"GR-2":[]}}
                        """, MediaType.APPLICATION_JSON));
        Map<String, List<GrInventoryProgressDTO.Line>> snapshot =
                client.approvedInventoryQuantities(context, Set.of("GR-1", "GR-2"));
        assertEquals(new BigDecimal("999999999.12345678"), snapshot.get("GR-1").getFirst().quantity());
        assertTrue(snapshot.get("GR-2").isEmpty());
        server.verify();
    }

    @Test
    void missingBatchSourceDoesNotBecomeZero() {
        InvRefClient client = client();
        server.expect(anything()).andRespond(withSuccess("{\"code\":\"0\",\"data\":{}}", MediaType.APPLICATION_JSON));
        assertThrows(BusinessException.class, () -> client.approvedInventoryQuantities(context, Set.of("GR-1")));
        server.verify();
    }

    @Test
    void twoHundredOneGrCodesUseTwoChunksRatherThanOneRequestPerGr() throws Exception {
        InvRefClient client = client();
        Set<String> codes = new LinkedHashSet<>();
        Map<String, List<GrInventoryProgressDTO.Line>> first = new LinkedHashMap<>();
        for (int index = 0; index < 201; index++) {
            codes.add("GR-" + index);
            if (index < 200) {
                first.put("GR-" + index, List.of());
            }
        }
        ObjectMapper mapper = new ObjectMapper();
        server.expect(requestTo("https://inventory.test/gr-po/inventory-approved-quantities"))
                .andRespond(withSuccess(mapper.writeValueAsString(Map.of("code", "0", "data", first)), MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://inventory.test/gr-po/inventory-approved-quantities"))
                .andExpect(content().json("[\"GR-200\"]"))
                .andRespond(withSuccess("{\"code\":\"0\",\"data\":{\"GR-200\":[]}}", MediaType.APPLICATION_JSON));
        assertEquals(201, client.approvedInventoryQuantities(context, codes).size());
        server.verify();
    }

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
