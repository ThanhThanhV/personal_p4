package com.xdp.po.integration;

import com.xdp.fm.sdk.payload.request.IntegratedTransactionRequest;
import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.projection.ItemPriceProjection;
import com.xdp.po.dto.projection.ItemPriceProjectionDTO;
import com.xdp.po.dto.search.PriceListHeaderSearch;
import com.xdp.po.integration.fm.PrFmHandler;
import com.xdp.po.repository.PriceListHeaderRepo;
import com.xdp.po.repository.PriceListTransactionRepo;
import com.xdp.po.service.PriceListHeaderService;
import com.xdp.po.service.PrHeaderService;
import com.xdp.po.service.PrTransactionService;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class MdCatalogConsumerCompatibilityTest {

    private final RequestContext context = RequestContext.of(137L, "tester");

    private final MdPoCatalog mdPoCatalog = mock(MdPoCatalog.class);

    @Test
    void priceLookupUsesMdItemCodeAndKeepsTheExactStoredPrice() {
        PriceListHeaderRepo repository = mock(PriceListHeaderRepo.class);
        PriceListHeaderService service = new PriceListHeaderService(repository, mock(PriceListTransactionRepo.class),
                mock(SupportService.class), mock(ExecuteCrmMdService.class), mock(EntityReferenceResolver.class),
                mdPoCatalog);
        PriceListHeaderSearch search = new PriceListHeaderSearch();
        search.setItemCodes(Set.of("ITEM_1"));
        search.setPurchaseType("centralized");
        ItemDTO item = ItemDTO.builder().id(10L).code("ITEM_1").build();
        BigDecimal exactPrice = new BigDecimal("9007199254740993.123456");
        ItemPriceProjectionDTO stored = ItemPriceProjectionDTO.builder().itemId(10L).itemCode("OLD_CODE")
                .unit("EA").unitCost(exactPrice).purchaseType("centralized").build();
        when(mdPoCatalog.itemsByCodes(context, Set.of("ITEM_1"))).thenReturn(Map.of("ITEM_1", item));
        when(repository.getItemPrices(137L, Set.of(10L), "centralized")).thenReturn(Stream.of(stored));

        List<ItemPriceProjection> prices = service.getItemPrices(context, search);

        assertThat(prices).singleElement().satisfies(price -> {
            assertThat(price.getItemCode()).isEqualTo("ITEM_1");
            assertThat(price.getUnitCost()).isEqualByComparingTo(exactPrice);
            assertThat(price.getUnit()).isEqualTo("EA");
        });
        verify(mdPoCatalog).itemsByCodes(context, Set.of("ITEM_1"));
        verifyNoMoreInteractions(mdPoCatalog);
    }

    @Test
    void fmConversionUsesMdGroupCodeAndPreservesBudgetAmount() throws Exception {
        PrFmHandler handler = new PrFmHandler(mock(PrHeaderService.class), mock(PrTransactionService.class));
        OrgSharedService organizations = mock(OrgSharedService.class);
        ReflectionTestUtils.setField(handler, "mdPoCatalog", mdPoCatalog);
        ReflectionTestUtils.setField(handler, "orgSharedService", organizations);
        ReflectionTestUtils.setField(handler, "application", "scm-po-service");
        PrHeaderDTO header = new PrHeaderDTO();
        header.setCode("PR_1");
        header.setOrgId(20L);
        header.setCurrency("VND");
        header.setRequestDate(Instant.parse("2026-11-16T00:00:00Z"));
        PrTransactionDTO transaction = new PrTransactionDTO();
        transaction.setCode("LINE_1");
        transaction.setItemId(10L);
        transaction.setOrgId(20L);
        BigDecimal exactAmount = new BigDecimal("9007199254740993.123456");
        transaction.setBaseAmount(exactAmount);
        ItemDTO item = ItemDTO.builder().id(10L).code("ITEM_1").goodsGroupCode("GROUP_1").build();
        when(mdPoCatalog.itemsByIds(context, Set.of(10L))).thenReturn(Map.of(10L, item));
        when(organizations.getOrgInfos(137L, "tester", Set.of(20L)))
                .thenReturn(Map.of(20L, Map.of("code", "ORG_1")));

        IntegratedTransactionRequest payload = handler.convertData(context, header, List.of(transaction), Set.of());

        assertThat(payload.getBudgetTransactionDTOs()).singleElement().satisfies(budget -> {
            assertThat(budget.getAmountBeforeTax()).isEqualByComparingTo(exactAmount);
            assertThat(budget.getAmountAfterTax()).isEqualByComparingTo(exactAmount);
            assertThat(budget.getConversionField()).containsEntry("itemGroupScm", "GROUP_1")
                    .containsEntry("orgCode", "ORG_1");
        });
        verify(mdPoCatalog).itemsByIds(context, Set.of(10L));
        verifyNoMoreInteractions(mdPoCatalog);
    }
}
