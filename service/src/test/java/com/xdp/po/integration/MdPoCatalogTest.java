package com.xdp.po.integration;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.md.sdk.dto.SiteDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.md.sdk.dto.record.CategoryRecords;
import com.xdp.md.sdk.dto.record.ItemRecords;
import com.xdp.md.sdk.dto.request.CategoryRequests;
import com.xdp.md.sdk.dto.request.ItemRequests;
import com.xdp.md.sdk.dto.request.StorageRequests;
import com.xdp.md.sdk.shared.CategorySharedService;
import com.xdp.md.sdk.shared.ItemSharedService;
import com.xdp.md.sdk.shared.PurGroupSharedService;
import com.xdp.md.sdk.shared.PurOrgSharedService;
import com.xdp.md.sdk.shared.SiteSharedService;
import com.xdp.md.sdk.shared.WarehouseSharedService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MdPoCatalogTest {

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

    @InjectMocks
    private MdPoCatalog catalog;

    private final RequestContext context = RequestContext.of(137L, "tester");

    @Test
    void allSitesCallsStorageContractsAll() {
        SiteDTO site = SiteDTO.builder().id(10L).code("SITE-1").name("Site 1").build();
        when(siteSharedService.list(eq(137L), eq("tester"), any(StorageRequests.SearchRequest.class)))
                .thenReturn(List.of(site));

        List<SiteDTO> result = catalog.allSites(context);

        assertThat(result).containsExactly(site);
        verify(siteSharedService).list(eq(137L), eq("tester"), any(StorageRequests.SearchRequest.class));
    }

    @Test
    void allWarehousesCallsStorageContractsAll() {
        WarehouseDTO wh = WarehouseDTO.builder().id(20L).code("WH-1").name("Warehouse 1").build();
        when(warehouseSharedService.list(eq(137L), eq("tester"), any(StorageRequests.SearchRequest.class)))
                .thenReturn(List.of(wh));

        List<WarehouseDTO> result = catalog.allWarehouses(context);

        assertThat(result).containsExactly(wh);
        verify(warehouseSharedService).list(eq(137L), eq("tester"), any(StorageRequests.SearchRequest.class));
    }

    @Test
    void allCategoriesPaginatesUntilAllLoaded() {
        CategoryDetailsDTO cat1 = CategoryDetailsDTO.builder().id(1L).code("CAT-1").build();
        CategoryDetailsDTO cat2 = CategoryDetailsDTO.builder().id(2L).code("CAT-2").build();

        CategoryRecords.PageRecord page0 = new CategoryRecords.PageRecord(List.of(cat1), 2, 0, 1);
        CategoryRecords.PageRecord page1 = new CategoryRecords.PageRecord(List.of(cat2), 2, 1, 1);

        when(categorySharedService.search(eq(137L), eq("tester"), argThat(s -> s.page() == 0))).thenReturn(page0);
        when(categorySharedService.search(eq(137L), eq("tester"), argThat(s -> s.page() == 1))).thenReturn(page1);

        List<CategoryDetailsDTO> result = catalog.allCategories(context);

        assertThat(result).containsExactly(cat1, cat2);
    }

    @Test
    void purchasingListsLoadEveryPageWithTheirCategoryType() {
        CategoryDetailsDTO first = CategoryDetailsDTO.builder().id(1L).code("FIRST").build();
        CategoryDetailsDTO second = CategoryDetailsDTO.builder().id(2L).code("SECOND").build();
        when(categorySharedService.search(eq(137L), eq("tester"), any())).thenAnswer(invocation -> {
            CategoryRequests.SearchRequest request = invocation.getArgument(2);
            assertThat(request.application()).isEqualTo("md-service");
            return new CategoryRecords.PageRecord(List.of(request.page() == 0 ? first : second), 2, request.page(), 1);
        });

        assertThat(catalog.allPurTypes(context)).containsExactly(first, second);
        assertThat(catalog.allPurDeliveries(context)).containsExactly(first, second);

        verify(categorySharedService, times(2)).search(eq(137L), eq("tester"), argThat(request -> request.types().equals(Set.of("pur-type"))));
        verify(categorySharedService, times(2)).search(eq(137L), eq("tester"), argThat(request -> request.types().equals(Set.of("pur-delivery"))));
    }

    @Test
    void itemsByIdsUnderLimitCallsServiceOnce() {
        ItemDTO item = ItemDTO.builder().id(10L).code("ITEM-1").goodsTypeCode("goods").build();
        when(itemSharedService.findMapByIds(137L, "tester", Set.of(10L)))
                .thenReturn(Map.of(10L, item));

        Map<Long, ItemDTO> result = catalog.itemsByIds(context, Set.of(10L));

        assertThat(result).containsEntry(10L, item);
        verify(itemSharedService, times(1)).findMapByIds(137L, "tester", Set.of(10L));
    }

    @Test
    void itemsByIdsOverLimitBatchesIntoChunksOf500() {
        Set<Long> ids = LongStream.rangeClosed(1, 550).boxed().collect(Collectors.toSet());
        when(itemSharedService.findMapByIds(eq(137L), eq("tester"), anySet())).thenAnswer(invocation -> {
            Set<Long> chunk = invocation.getArgument(2);
            assertThat(chunk.size()).isLessThanOrEqualTo(500);
            return chunk.stream().collect(Collectors.toMap(id -> id, id -> ItemDTO.builder().id(id).code("I-" + id).build()));
        });

        Map<Long, ItemDTO> result = catalog.itemsByIds(context, ids);

        assertThat(result).hasSize(550);
        verify(itemSharedService, times(2)).findMapByIds(eq(137L), eq("tester"), anySet());
    }

    @Test
    void itemsByCodesCaseInsensitiveReturnsTreeMap() {
        ItemDTO item = ItemDTO.builder().id(10L).code("item-abc").build();
        when(itemSharedService.findMapByCodes(137L, "tester", Set.of("ITEM-ABC"), true))
                .thenReturn(Map.of("item-abc", item));

        Map<String, ItemDTO> result = catalog.itemsByCodes(context, Set.of("ITEM-ABC"), true);

        assertThat(result.get("item-abc")).isEqualTo(item);
        assertThat(result.get("ITEM-ABC")).isEqualTo(item);
        assertThat(result.get("Item-Abc")).isEqualTo(item);
    }

    @Test
    void itemsWithExchangesLoadsExchangesAndAttachesToItemDTO() {
        ItemDTO item = ItemDTO.builder().id(10L).code("ITEM-1").unit("BOX").build();
        when(itemSharedService.findMapByIds(137L, "tester", Set.of(10L)))
                .thenReturn(Map.of(10L, item));

        ItemExchangeDTO exchange = ItemExchangeDTO.builder()
                .fromUnit("BOX").toUnit("EA").rate(BigDecimal.TEN).build();
        when(itemSharedService.findExchangeMapByItemIds(137L, "tester", Set.of(10L)))
                .thenReturn(Map.of(10L, List.of(exchange)));

        Map<Long, ItemDTO> result = catalog.itemsWithExchangesByIds(context, Set.of(10L));

        assertThat(result).containsKey(10L);
        assertThat(result.get(10L).getExchanges()).containsExactly(exchange);
    }

    @Test
    void loadExchangesHandlesNullAndEmptySafely() {
        catalog.loadExchanges(context, null);
        catalog.loadExchanges(context, List.of());
        verifyNoInteractions(itemSharedService);
    }

    @Test
    void sitesAndWarehousesLookupByCodesAndIds() {
        SiteDTO site = SiteDTO.builder().id(10L).code("SITE-1").name("Site").build();
        WarehouseDTO wh = WarehouseDTO.builder().id(20L).code("WH-1").name("Warehouse").build();
        CategoryDetailsDTO cat = CategoryDetailsDTO.builder().id(30L).code("CAT-1").build();

        when(siteSharedService.findMapByIds(137L, "tester", Set.of(10L))).thenReturn(Map.of(10L, site));
        when(siteSharedService.findMapByCodes(137L, "tester", Set.of("SITE-1"))).thenReturn(Map.of("SITE-1", site));
        when(warehouseSharedService.findMapByIds(137L, "tester", Set.of(20L))).thenReturn(Map.of(20L, wh));
        when(warehouseSharedService.findMapByCodes(137L, "tester", Set.of("WH-1"))).thenReturn(Map.of("WH-1", wh));
        when(categorySharedService.mapByIds(137L, "tester", Set.of(30L))).thenReturn(Map.of(30L, cat));

        assertThat(catalog.sitesByIds(context, Set.of(10L))).containsEntry(10L, site);
        assertThat(catalog.sitesByCodes(context, Set.of("SITE-1"))).containsEntry("SITE-1", site);
        assertThat(catalog.warehousesByIds(context, Set.of(20L))).containsEntry(20L, wh);
        assertThat(catalog.warehousesByCodes(context, Set.of("WH-1"))).containsEntry("WH-1", wh);
        assertThat(catalog.categoriesByIds(context, Set.of(30L))).containsEntry(30L, cat);
        assertThat(catalog.itemIdsByCodes(context, Set.of())).isEmpty();
        assertThat(catalog.siteIdsByCodes(context, Set.of("SITE-1"))).containsExactly(10L);
        assertThat(catalog.warehouseIdsByCodes(context, Set.of("WH-1"))).containsExactly(20L);
    }

    @Test
    void itemIdsForSqlLikeUnfilteredReturnsNegativeOne() {
        assertThat(catalog.itemIdsForSqlLike(context, null, null)).containsExactly(-1L);
        assertThat(catalog.itemIdsForSqlLike(context, "#", "#")).containsExactly(-1L);
    }

    @Test
    void itemIdsForSqlLikeSearchesAndFiltersByPattern() {
        ItemDTO match = ItemDTO.builder().id(100L).code("TPS-001").name("Bột mì").build();
        ItemDTO nonMatch = ItemDTO.builder().id(101L).code("XYZ-002").name("Đường").build();

        ItemRecords.PageRecord page = new ItemRecords.PageRecord(List.of(match, nonMatch), 2L, 0, 2);
        when(itemSharedService.searchV2(eq(137L), eq("tester"), any(ItemRequests.SearchRequest.class)))
                .thenReturn(page);

        Set<Long> ids = catalog.itemIdsForSqlLike(context, "bột", null);

        assertThat(ids).containsExactly(100L);
    }
}

