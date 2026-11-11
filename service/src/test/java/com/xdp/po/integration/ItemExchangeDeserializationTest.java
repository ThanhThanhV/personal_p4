package com.xdp.po.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.md.sdk.shared.CategorySharedService;
import com.xdp.md.sdk.shared.ItemSharedService;
import com.xdp.md.sdk.shared.PurGroupSharedService;
import com.xdp.md.sdk.shared.PurOrgSharedService;
import com.xdp.md.sdk.shared.SiteSharedService;
import com.xdp.md.sdk.shared.WarehouseSharedService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * Kiểm chứng giải quyết triệt để lỗi deserialization của ItemExchangeDTO (chứa itemCode và unrecognized fields)
 * trong luồng /gr-header/list-by và MdPoCatalog.loadExchanges.
 */
@ExtendWith(MockitoExtension.class)
class ItemExchangeDeserializationTest {

    @Mock
    private CategorySharedService categorySharedService;
    @Mock
    private ItemSharedService itemSharedService;
    @Mock
    private SiteSharedService siteSharedService;
    @Mock
    private WarehouseSharedService warehouseSharedService;
    @Mock
    private PurOrgSharedService purOrgSharedService;
    @Mock
    private PurGroupSharedService purGroupSharedService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void testItemExchangeDTO_DeserializationWithItemCodeAndUnknownFields() {
        // Payload JSON trả về từ MD endpoint /item/exchange/by-item-ids thường có itemCode và có thể có extra fields
        String jsonPayload = """
                {
                    "id": 1001,
                    "itemId": 501,
                    "itemCode": "VT001",
                    "companyId": 137,
                    "rate": 10.5,
                    "fromUnit": "CAI",
                    "toUnit": "HOP",
                    "wholeQuantityOnly": false,
                    "version": 1,
                    "unknownFutureProperty": "some_value"
                }
                """;

        assertDoesNotThrow(() -> {
            ItemExchangeDTO dto = objectMapper.readValue(jsonPayload, ItemExchangeDTO.class);
            assertThat(dto).isNotNull();
            assertThat(dto.getId()).isEqualTo(1001L);
            assertThat(dto.getItemId()).isEqualTo(501L);
            assertThat(dto.getItemCode()).isEqualTo("VT001");
            assertThat(dto.getRate()).isEqualByComparingTo(new BigDecimal("10.5"));
            assertThat(dto.getFromUnit()).isEqualTo("CAI");
            assertThat(dto.getToUnit()).isEqualTo("HOP");
        });
    }

    @Test
    void testMdPoCatalog_LoadExchanges_EnrichesItemsProperly() {
        MdPoCatalog catalog = new MdPoCatalog(
                categorySharedService,
                itemSharedService,
                siteSharedService,
                warehouseSharedService,
                purOrgSharedService,
                purGroupSharedService
        );

        RequestContext context = RequestContext.of(137L, "test_user");

        ItemDTO item = new ItemDTO();
        item.setId(501L);
        item.setCode("VT001");

        ItemExchangeDTO exchange = ItemExchangeDTO.builder()
                .id(1001L)
                .itemId(501L)
                .itemCode("VT001")
                .companyId(137L)
                .rate(BigDecimal.TEN)
                .fromUnit("CAI")
                .toUnit("HOP")
                .build();

        when(itemSharedService.findExchangeMapByItemIds(eq(137L), eq("test_user"), anySet()))
                .thenReturn(Map.of(501L, List.of(exchange)));

        assertDoesNotThrow(() -> catalog.loadExchanges(context, List.of(item)));

        assertThat(item.getExchanges()).hasSize(1);
        assertThat(item.getExchanges().getFirst().getItemCode()).isEqualTo("VT001");
        assertThat(item.getExchanges().getFirst().getRate()).isEqualByComparingTo(BigDecimal.TEN);
    }
}

