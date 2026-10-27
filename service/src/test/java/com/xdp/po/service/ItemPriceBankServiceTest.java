package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.ItemPriceBankDTO;
import com.xdp.po.model.ItemPriceBank;
import com.xdp.po.repository.ItemPriceBankRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ItemPriceBankServiceTest {

    private final RequestContext context = RequestContext.of(137L, "price-test");
    private final ItemPriceBankRepo repo = mock(ItemPriceBankRepo.class);
    private final EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
    private final ExecuteCrmMdService executeCrmMdService = mock(ExecuteCrmMdService.class);
    private final ItemPriceBankService service = new ItemPriceBankService(repo, resolver, executeCrmMdService);

    @Test
    void createUsesResolvedIdsAndSavesAllSupplierPricesTogetherWithoutInventoryLookup() {
        ItemPriceBank existing = ItemPriceBank.builder().id(1L).itemId(10L).supplier("SUP-1")
                .minCost(new BigDecimal("7")).maxCost(new BigDecimal("12")).build();
        when(repo.findByCompanyIdAndSupplierIn(137L, Set.of("SUP-1", "SUP-2")))
                .thenReturn(List.of(existing));

        service.create(context, 100L, Map.of(
                "SUP-1", Map.of("ITEM-1", price(10L, "5"), "ITEM-2", price(20L, "20")),
                "SUP-2", Map.of("ITEM-1", price(10L, "15"))));

        verifyNoInteractions(resolver, executeCrmMdService);
        verify(repo).findByCompanyIdAndSupplierIn(137L, Set.of("SUP-1", "SUP-2"));
        verify(repo).saveAll(argThat((Iterable<ItemPriceBank> rows) -> {
            assertThat(rows).hasSize(3);
            assertThat(rows).filteredOn(row -> "SUP-1".equals(row.getSupplier()) && row.getItemId().equals(10L))
                    .containsExactly(existing);
            assertThat(rows).filteredOn(row -> row != existing).allSatisfy(row -> {
                assertThat(row.getCompanyId()).isEqualTo(137L);
                assertThat(row.getPoId()).isEqualTo(100L);
                assertThat(row.getUnit()).isEqualTo("EA");
                assertThat(row.getItemId()).isPositive();
                assertThat(row.getId()).isNotNull();
            });
            return true;
        }));
        verifyNoMoreInteractions(repo);
        assertThat(existing.getMinCost()).isEqualByComparingTo("5");
        assertThat(existing.getMaxCost()).isEqualByComparingTo("12");
        assertThat(existing.getLastCost()).isEqualByComparingTo("5");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {-1L, 0L})
    void createRejectsUnresolvedItemBeforeReadingOrChangingPrices(Long itemId) {
        ItemPriceBankDTO invalid = price(itemId, "5");

        assertThatThrownBy(() -> service.create(context, 100L,
                Map.of("SUP-1", Map.of("ITEM-1", price(10L, "1"), "INVALID", invalid))))
                .isInstanceOf(BusinessException.class);

        verifyNoInteractions(repo, resolver, executeCrmMdService);
    }

    @Test
    void createSkipsAllIoWhenNoPriceNeedsProcessing() {
        service.create(context, 100L, Map.of("SUP-1", Map.of("ITEM-1", new ItemPriceBankDTO()),
                "SUP-2", Map.of()));

        verifyNoInteractions(repo, resolver, executeCrmMdService);
    }

    @Test
    void thousandItemsUseOneRepositoryReadAndOneSaveWithoutAnyReferenceLookup() {
        Map<String, ItemPriceBankDTO> prices = LongStream.rangeClosed(1, 1000).boxed()
                .collect(Collectors.toMap(id -> "ITEM-" + id, id -> price(id, "10")));

        service.create(context, 100L, Map.of("SUP-1", prices));

        verify(repo).findByCompanyIdAndSupplierIn(137L, Set.of("SUP-1"));
        verify(repo).saveAll(argThat((Iterable<ItemPriceBank> rows) -> {
            assertThat(rows).hasSize(1000);
            return true;
        }));
        verifyNoMoreInteractions(repo);
        verifyNoInteractions(resolver, executeCrmMdService);
    }

    @Test
    void differentCodesForSameSupplierItemDoNotCreateDuplicatePriceRows() {
        service.create(context, 100L, Map.of("SUP-1", Map.of(
                "CODE-1", price(10L, "5"), "CODE-ALIAS", price(10L, "12"))));

        verify(repo).saveAll(argThat((Iterable<ItemPriceBank> rows) -> {
            assertThat(rows).singleElement().satisfies(row -> {
                assertThat(row.getItemId()).isEqualTo(10L);
                assertThat(row.getMinCost()).isEqualByComparingTo("5");
                assertThat(row.getMaxCost()).isEqualByComparingTo("12");
            });
            return true;
        }));
        verifyNoInteractions(resolver, executeCrmMdService);
    }

    private ItemPriceBankDTO price(Long itemId, String cost) {
        return ItemPriceBankDTO.builder().itemId(itemId).unitCost(new BigDecimal(cost)).unit("EA").build();
    }
}
