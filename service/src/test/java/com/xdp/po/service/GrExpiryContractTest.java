package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.config.JsonObjectConfig;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InvTransactionDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.utils.ReceiptExpiryRules;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GrExpiryContractTest {

    @Test
    void poServiceToPoSdkToInventoryKeepsDatesAndFrozenSnapshot() throws Exception {
        Instant date = Instant.parse("2026-10-10T05:00:00Z");
        GrTransactionDTO source = GrTransactionDTO.builder().id(100L).itemId(10L).itemCode("ITEM")
                .manufacturedAt(date).data(Map.of("custom", "keep", "serialPolicy", Map.of("tracked", true))).build();
        GrReceiptExpiryService.capture(GrHeaderDTO.builder().transType("GR-PO").transDate(date).syncAuto(true).build(),
                source, null, ItemDTO.builder().id(10L).code("ITEM").expiryManaged(true)
                        .expiryCalculationMethod("MANUFACTURE_DATE").expiryDays(30).build(), date, true);
        ObjectMapper mapper = new JsonObjectConfig().objectMapper();
        // Hai DTO cùng tên ở service/SDK; dùng tên đầy đủ tại duy nhất ranh giới contract này.
        com.xdp.scm_po.sdk.dto.GrTransactionDTO shared = mapper.convertValue(source,
                com.xdp.scm_po.sdk.dto.GrTransactionDTO.class);
        InvTransactionDTO received = mapper.readValue(mapper.writeValueAsString(shared), InvTransactionDTO.class);
        assertThat(received.getManufacturedAt()).isEqualTo(source.getManufacturedAt());
        assertThat(received.getExpiredAt()).isEqualTo(source.getExpiredAt());
        assertThat(received.getData()).containsEntry("custom", "keep").containsKey("serialPolicy");
        ReceiptExpiryRules.validateStored(received, date);
        assertThat(ReceiptExpiryRules.snapshot(received).get("frozen")).isEqualTo(true);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void manualExpiryPayloadUsesTheSameTimestampsThroughPoAndInventory(boolean auto) throws Exception {
        ObjectMapper mapper = new JsonObjectConfig().objectMapper();
        GrTransactionDTO source = mapper.readValue("""
                {
                  "id": 100,
                  "itemId": 10,
                  "itemCode": "ITEM",
                  "manufacturedAt": "2026-10-01T00:00:00+07:00",
                  "expiredAt": "2026-11-01T00:00:00+07:00",
                  "data": {"custom": "keep", "serialPolicy": {"tracked": true}}
                }
                """, GrTransactionDTO.class);
        Instant date = Instant.parse("2026-10-10T05:00:00Z");
        Instant suppliedManufacture = source.getManufacturedAt();
        Instant suppliedExpiry = source.getExpiredAt();
        GrReceiptExpiryService.capture(GrHeaderDTO.builder().transType("GR-PO").transDate(date).syncAuto(auto).build(),
                source, null, ItemDTO.builder().id(10L).code("ITEM").expiryManaged(true)
                        .expiryCalculationMethod("MANUAL").build(), date, true);
        // Hai DTO cùng tên ở service/SDK; kiểm tra đúng JSON nguồn FE qua từng ranh giới.
        com.xdp.scm_po.sdk.dto.GrTransactionDTO shared = mapper.convertValue(source,
                com.xdp.scm_po.sdk.dto.GrTransactionDTO.class);
        InvTransactionDTO received = mapper.readValue(mapper.writeValueAsString(shared), InvTransactionDTO.class);

        assertThat(received.getManufacturedAt()).isEqualTo(suppliedManufacture)
                .isEqualTo(Instant.parse("2026-09-30T17:00:00Z"));
        assertThat(received.getExpiredAt()).isEqualTo(suppliedExpiry)
                .isEqualTo(Instant.parse("2026-10-31T17:00:00Z"));
        assertThat(received.getData()).containsEntry("custom", "keep")
                .containsEntry("serialPolicy", Map.of("tracked", true));
        ReceiptExpiryRules.validateStored(received, date);
    }
}
