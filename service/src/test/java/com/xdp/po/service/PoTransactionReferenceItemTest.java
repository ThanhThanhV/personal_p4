package com.xdp.po.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.controller.PoTransactionController;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.projection.PoTransactionRefProjection;
import com.xdp.po.dto.search.PoTransactionSearch;
import com.xdp.po.factory.PoTransactionExtensionFactory;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.request.SiteRequest;
import com.xdp.scm_inv.sdk.dto.request.IDTypeRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.projection.SpelAwareProxyProjectionFactory;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PoTransactionReferenceItemTest {

    private final RequestContext context = RequestContext.of(137L, "reference-test");
    private final PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
    private final MdPoCatalog mdCatalog = mock(MdPoCatalog.class);
    private final EntityReferenceResolver entityReferenceResolver = new EntityReferenceResolver(mdCatalog);
    private final PoTransactionService service = new PoTransactionService(
            poTransactionRepo, mock(SupportService.class), mock(PoHeaderService.class),
            mock(TransactionProcessor.class), mdCatalog, mock(SharedItemWarehouseAPI.class),
            entityReferenceResolver, mock(RefUsagePoService.class), mock(PoTransactionExtensionFactory.class));
    private final PageRequest pageable = PageRequest.of(0, 20);

    @ParameterizedTest
    @CsvSource({"MANUFACTURE_DATE,30", "TRANSACTION_DATE,60", "MANUAL,"})
    void apiReturnsCurrentItemLotAndExpiryConfiguration(String method, Integer days) throws Exception {
        givenPage(List.of(reference(101L, 10L)), 31);
        givenItems(Map.of(10L, managedItem(method, days, 3L)));

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PoTransactionController(service))
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver()).build();
        MvcResult result = mvc.perform(post("/po-transaction/search-ref-for-gr")
                        .header("cid", "137").header("uid", "reference-test")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"poHeaderId\":2000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].itemOrigin.lotManaged").value(true))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.useManualLot").value(true))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.expiryManaged").value(true))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.expiryCalculationMethod").value(method))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.expiryPolicyVersion").value(3))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.id").value(10))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.code").value("FOOD-001"))
                .andExpect(jsonPath("$.data.content[0].itemType").value("item"))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.goodsTypeCode").value("TYPE_FOOD"))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.serialRequired").value(true))
                .andExpect(jsonPath("$.data.content[0].itemOrigin.sku").value("SKU-FOOD-001"))
                .andExpect(jsonPath("$.data.content[0].item").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].lotManaged").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].useManualLot").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].expiryManaged").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].expiryCalculationMethod").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].expiryDays").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].expiryPolicyVersion").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].data.custom").value("keep"))
                .andReturn();

        JsonNode response = new ObjectMapper().readTree(result.getResponse().getContentAsString());
        assertThat(response.at("/data/content/0/itemOrigin/expiryDays").isNull() ||
                response.at("/data/content/0/itemOrigin/expiryDays").isMissingNode()).isEqualTo(days == null);
        if (days != null) {
            assertThat(response.at("/data/content/0/itemOrigin/expiryDays").intValue()).isEqualTo(days);
        }
        verify(mdCatalog).itemsByIds(argThat(request -> request != null && Long.valueOf(137L).equals(request.getCompanyId())), eq(Set.of(10L)));
        verifyNoMoreInteractions(mdCatalog);
    }

    @Test
    void repeatedItemsUseOneBatchAndPreserveReferenceDataAndPagination() {
        List<PoTransactionRefProjection> rows = LongStream.rangeClosed(1, 1000)
                .mapToObj(id -> reference(id, id % 2 == 0 ? 10L : 20L)).toList();
        PageRequest largePage = PageRequest.of(0, 1000);
        when(poTransactionRepo.searchRefForGR(137L, 2000L, Set.of(-1L), -1L, -1L,
                false, -1, largePage)).thenReturn(new PageImpl<>(rows, largePage, 1200));
        givenItems(Map.of(10L, managedItem("MANUFACTURE_DATE", 30, 3L),
                20L, ItemDTO.builder().id(20L).code("STEEL").name("Thep")
                        .lotManaged(true).useManualLot(false).expiryManaged(false).expiryPolicyVersion(2L).build()));

        Page<PoTransactionDTO> page = service.searchRefForGR(context, search(), largePage);

        assertThat(page.getTotalElements()).isEqualTo(1200);
        assertThat(page.getContent()).hasSize(1000).allSatisfy(line -> {
            assertThat(line.getData()).containsEntry("custom", "keep");
            assertThat(line.getReceivingTolerance().getType()).isEqualTo("over_delivery");
            assertThat(line.getRemainingInfo().getUsedQuantity()).isEqualByComparingTo("2");
            assertThat(line.getQuantity()).isEqualByComparingTo("10");
            assertThat(line.getUnit()).isEqualTo("BOX");
            assertThat(line.getItemOrigin().getExpiryManaged()).isEqualTo(line.getItemId().equals(10L));
        });
        ItemDTO firstItem = page.getContent().getFirst().getItemOrigin();
        assertThat(page.getContent()).filteredOn(line -> line.getItemId().equals(firstItem.getId()))
                .allSatisfy(line -> assertThat(line.getItemOrigin()).isSameAs(firstItem));
        verify(mdCatalog).itemsByIds(context, Set.of(10L, 20L));
        verifyNoMoreInteractions(mdCatalog);
        verify(poTransactionRepo).searchRefForGR(137L, 2000L, Set.of(-1L), -1L, -1L,
                false, -1, largePage);
        verifyNoMoreInteractions(poTransactionRepo);
    }

    @Test
    void legacyNullPolicyVersionIsReadAsOneWithoutChangingItemOrMetadata() {
        givenPage(List.of(reference(101L, 10L)), 1);
        ItemDTO item = managedItem("MANUAL", null, null);
        givenItems(Map.of(10L, item));

        PoTransactionDTO line = service.searchRefForGR(context, search(), pageable).getContent().getFirst();

        assertThat(line.getItemOrigin().getExpiryPolicyVersion()).isEqualTo(1L);
        assertThat(line.getItemOrigin()).isNotSameAs(item);
        assertThat(line.getItemOrigin().getSku()).isEqualTo(item.getSku());
        assertThat(line.getItemOrigin().getSerialRequired()).isEqualTo(item.getSerialRequired());
        assertThat(line.getData()).containsEntry("custom", "keep").doesNotContainKey("expiryPolicy");
        assertThat(item.getExpiryPolicyVersion()).isNull();
    }

    @Test
    void missingItemDoesNotInventDisabledExpiryConfiguration() {
        givenPage(List.of(reference(101L, 10L)), 1);
        givenItems(Map.of());

        PoTransactionDTO line = service.searchRefForGR(context, search(), pageable).getContent().getFirst();

        assertThat(line.getItemId()).isEqualTo(10L);
        assertThat(line.getItemOrigin()).isNull();
    }

    @Test
    void nullExpiryManagedRemainsVisibleInsteadOfBecomingFalse() {
        givenPage(List.of(reference(101L, 10L)), 1);
        givenItems(Map.of(10L, ItemDTO.builder().id(10L).code("LEGACY").expiryManaged(null).build()));

        PoTransactionDTO line = service.searchRefForGR(context, search(), pageable).getContent().getFirst();

        assertThat(line.getItemOrigin().getExpiryManaged()).isNull();
        assertThat(line.getItemOrigin().getExpiryPolicyVersion()).isEqualTo(1L);
    }

    @Test
    void eachSearchUsesCurrentItemConfigurationAndKeepsExistingBaseUnit() {
        givenPage(List.of(reference(101L, 10L)), 1);
        when(mdCatalog.itemsByIds(context, Set.of(10L)))
                .thenReturn(Map.of(10L, managedItem("MANUFACTURE_DATE", 30, 1L)))
                .thenReturn(Map.of(10L, managedItem("TRANSACTION_DATE", 60, 2L)));

        PoTransactionDTO first = service.searchRefForGR(context, search(), pageable).getContent().getFirst();
        PoTransactionDTO second = service.searchRefForGR(context, search(), pageable).getContent().getFirst();

        assertThat(first.getItemOrigin().getExpiryDays()).isEqualTo(30);
        assertThat(second.getItemOrigin().getExpiryDays()).isEqualTo(60);
        assertThat(second.getItemOrigin().getExpiryPolicyVersion()).isEqualTo(2L);
        assertThat(second.getItemType()).isEqualTo("item");
        assertThat(second.getGoodsGroupCode()).isEqualTo("FOOD");
        assertThat(second.getUnitBase()).isEqualTo("KG");
        PoTransactionDTO existing = PoTransactionDTO.builder().itemId(10L).unitBase("EXISTING").build();
        entityReferenceResolver.resolvePoTransactions(context, List.of(existing));
        assertThat(existing.getUnitBase()).isEqualTo("EXISTING");
    }

    @Test
    void currentItemMetadataDoesNotReplaceExistingTransactionSnapshot() {
        PoTransactionRefProjection projection = mock(PoTransactionRefProjection.class);
        Map<String, Object> frozenPolicy = Map.of("policyVersion", 1, "frozen", true);
        Map<String, Object> data = Map.of("custom", "keep", "expiryPolicy", frozenPolicy);
        when(projection.getItemId()).thenReturn(10L);
        when(projection.getDataMap()).thenReturn(data);
        givenPage(List.of(projection), 1);
        givenItems(Map.of(10L, managedItem("MANUFACTURE_DATE", 30, 3L)));

        PoTransactionDTO line = service.searchRefForGR(context, search(), pageable).getContent().getFirst();

        assertThat(line.getItemOrigin().getExpiryPolicyVersion()).isEqualTo(3L);
        assertThat(line.getData()).containsEntry("expiryPolicy", frozenPolicy).containsEntry("custom", "keep");
        assertThat(data).hasSize(2);
    }

    @Test
    void clientCannotInjectItemMetadataWhenReadingTransactionRequest() throws Exception {
        PoTransactionDTO request = new ObjectMapper().readValue("""
                {
                  "itemId": 10,
                  "itemCode": "FOOD-001",
                  "data": {"custom": "keep"},
                  "itemOrigin": {"id": 20, "expiryManaged": false, "expiryPolicyVersion": 99},
                  "item": {"id": 30, "expiryManaged": false}
                }
                """, PoTransactionDTO.class);

        assertThat(request.getItemId()).isEqualTo(10L);
        assertThat(request.getItemCode()).isEqualTo("FOOD-001");
        assertThat(request.getItemOrigin()).isNull();
        assertThat(request.getData()).containsEntry("custom", "keep");
    }

    @Test
    void emptyPageDoesNotCallInventory() {
        givenPage(List.of(), 0);

        assertThat(service.searchRefForGR(context, search(), pageable)).isEmpty();

        verifyNoInteractions(mdCatalog);
    }

    @Test
    void inventoryFailureIsNotHiddenAsUnmanagedItem() {
        givenPage(List.of(reference(101L, 10L)), 1);
        when(mdCatalog.itemsByIds(context, Set.of(10L))).thenThrow(new IllegalStateException("Inventory unavailable"));

        assertThatThrownBy(() -> service.searchRefForGR(context, search(), pageable))
                .isInstanceOf(IllegalStateException.class).hasMessage("Inventory unavailable");
    }

    @Test
    void grSourceWithNoOptionalItemTypeReturnsWithoutNullSetLookup() {
        SiteRequest input = mock(SiteRequest.class);
        when(input.getRequests()).thenReturn(List.of());
        assertThat(service.getListByForGR(context, input)).isEmpty();
        verifyNoInteractions(mdCatalog);
    }

    @Test
    void bindingUsesBusinessItemTypeWithoutReplacingCategoryCode() {
        ItemDTO item = managedItem("MANUAL", null, 1L);
        PoTransactionDTO line = new PoTransactionDTO();
        line.setItemId(item.getId());
        line.setItemCode(item.getCode());
        when(mdCatalog.itemsByIds(context, Set.of(10L))).thenReturn(Map.of(10L, item));
        when(mdCatalog.itemsByCodes(context, Set.of(item.getCode()))).thenReturn(Map.of(item.getCode(), item));
        when(mdCatalog.itemsWithExchangesByCodes(context, Set.of(item.getCode())))
                .thenReturn(Map.of(item.getCode(), item));

        service.processBindData(context, List.of(line), false);

        assertThat(line.getItemType()).isEqualTo("item");
        assertThat(line.getItemOrigin().getGoodsTypeCode()).isEqualTo("TYPE_FOOD");
        verify(mdCatalog).itemsWithExchangesByCodes(context, Set.of(item.getCode()));
    }

    @Test
    void grSourceFilterUsesCategoryInfoItemTypeEvenWhenCategoryCodeLooksLikeAnotherType() {
        ItemDTO material = ItemDTO.builder().id(10L).code("MATERIAL").goodsTypeCode("ZMAT")
                .itemType("raw_material").build();
        ItemDTO expense = ItemDTO.builder().id(11L).code("EXPENSE").goodsTypeCode("item")
                .itemType("service").build();
        PoTransactionDTO materialLine = new PoTransactionDTO();
        materialLine.setId(101L);
        materialLine.setItemId(10L);
        materialLine.setItemCode("MATERIAL");
        PoTransactionDTO expenseLine = new PoTransactionDTO();
        expenseLine.setId(102L);
        expenseLine.setItemId(11L);
        expenseLine.setItemCode("EXPENSE");
        PoTransactionService target = spy(service);
        doReturn(List.of(materialLine, expenseLine)).when(target).listByHeaderIds(context, "#", Set.of(2000L));
        doReturn(List.of()).when(target).listByTransactionIds(context, "#", Set.of());
        SiteRequest input = mock(SiteRequest.class);
        IDTypeRequest reference = mock(IDTypeRequest.class);
        when(input.getRequests()).thenReturn(List.of(reference));
        when(input.getItemType()).thenReturn("item");
        when(reference.getId()).thenReturn(2000L);
        when(reference.getType()).thenReturn("HEADER");
        when(mdCatalog.itemsByCodes(context, Set.of("MATERIAL", "EXPENSE")))
                .thenReturn(Map.of("MATERIAL", material, "EXPENSE", expense));
        when(mdCatalog.itemsByCodes(context, Set.of("MATERIAL"))).thenReturn(Map.of("MATERIAL", material));
        when(mdCatalog.itemsByIds(context, Set.of(10L))).thenReturn(Map.of(10L, material));
        when(mdCatalog.itemsWithExchangesByCodes(context, Set.of("MATERIAL"))).thenReturn(Map.of("MATERIAL", material));

        assertThat(target.getListByForGR(context, input)).containsExactly(materialLine);
        assertThat(materialLine.getItemType()).isEqualTo("raw_material");
    }

    private PoTransactionSearch search() {
        return PoTransactionSearch.builder().poHeaderId(2000L).build();
    }

    private void givenPage(List<PoTransactionRefProjection> rows, long total) {
        when(poTransactionRepo.searchRefForGR(anyLong(), anyLong(), anySet(), anyLong(), anyLong(),
                anyBoolean(), anyInt(), any())).thenReturn(new PageImpl<>(rows, pageable, total));
    }

    private void givenItems(Map<Long, ItemDTO> items) {
        when(mdCatalog.itemsByIds(any(), anySet())).thenReturn(items);
    }

    private ItemDTO managedItem(String method, Integer days, Long version) {
        return ItemDTO.builder().id(10L).code("FOOD-001").name("Thuc pham")
                .sku("SKU-FOOD-001").serialRequired(true).serialSupplierRequired(true)
                .goodsTypeCode("TYPE_FOOD").itemType("item").goodsGroupCode("FOOD").unit("KG")
                .lotManaged(true).useManualLot(true).expiryManaged(true)
                .expiryCalculationMethod(method).expiryDays(days).expiryPolicyVersion(version).build();
    }

    private PoTransactionRefProjection reference(long id, long itemId) {
        return new SpelAwareProxyProjectionFactory().createProjection(PoTransactionRefProjection.class, Map.of(
                "id", id, "itemId", itemId, "unit", "BOX", "totalQuantity", BigDecimal.TEN,
                "draftQuantity", BigDecimal.ONE, "usedQuantity", BigDecimal.TWO,
                "maxAllowedQuantity", new BigDecimal("12"),
                "data", "{\"custom\":\"keep\",\"toleranceConfig\":{\"type\":\"over_delivery\",\"maxQuantity\":12}}"));
    }
}
