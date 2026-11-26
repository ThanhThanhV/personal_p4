package com.xdp.po.service.support;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.SiteDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.integration.MdPoCatalog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class EntityReferenceResolverTest {

    private final MdPoCatalog mdCatalog = mock(MdPoCatalog.class);
    private final EntityReferenceResolver resolver = new EntityReferenceResolver(mdCatalog);
    private final RequestContext context = mock(RequestContext.class);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "#"})
    void singleCodeLookupsSkipMissingCodes(String code) {
        assertThat(resolver.resolveItemId(context, code)).isEqualTo(-1L);
        assertThat(resolver.resolveSiteId(context, code)).isEqualTo(-1L);
        assertThat(resolver.resolveWarehouseId(context, code)).isEqualTo(-1L);

        verifyNoInteractions(mdCatalog);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"item", "asset", "service", "raw_material", "semi_finished", "finished_goods", "tools_equipment"})
    void bindsAuthoritativeItemTypeWithoutFallingBackToCategoryCode(String itemType) {
        ItemDTO item = ItemDTO.builder().id(10L).code("ITEM01").goodsTypeCode("item").itemType(itemType).build();
        when(mdCatalog.itemsByIds(context, Set.of(10L))).thenReturn(Map.of(10L, item));
        PoTransactionDTO first = new PoTransactionDTO();
        first.setItemId(10L);
        PoTransactionDTO second = new PoTransactionDTO();
        second.setItemId(10L);

        resolver.resolvePoTransactions(context, List.of(first, second));

        assertThat(first.getItemType()).isEqualTo(itemType);
        assertThat(second.getItemType()).isEqualTo(itemType);
        assertThat(first.getItemOrigin().getGoodsTypeCode()).isEqualTo("item");
        verify(mdCatalog).itemsByIds(context, Set.of(10L));
        verifyNoMoreInteractions(mdCatalog);
    }

    @Test
    void singleCodeLookupsUseSharedFindApiWithOriginalContext() {
        when(mdCatalog.itemsByCodes(context, Set.of("ITEM-1")))
                .thenReturn(Map.of("ITEM-1", ItemDTO.builder().id(10L).code("ITEM-1").build()));
        when(mdCatalog.sitesByCodes(context, Set.of("SITE-1")))
                .thenReturn(Map.of("SITE-1", SiteDTO.builder().id(20L).code("SITE-1").build()));
        when(mdCatalog.warehousesByCodes(context, Set.of("WH-1")))
                .thenReturn(Map.of("WH-1", WarehouseDTO.builder().id(30L).code("WH-1").build()));

        assertThat(resolver.resolveItemId(context, "ITEM-1")).isEqualTo(10L);
        assertThat(resolver.resolveSiteId(context, "SITE-1")).isEqualTo(20L);
        assertThat(resolver.resolveWarehouseId(context, "WH-1")).isEqualTo(30L);

        verify(mdCatalog).itemsByCodes(context, Set.of("ITEM-1"));
        verify(mdCatalog).sitesByCodes(context, Set.of("SITE-1"));
        verify(mdCatalog).warehousesByCodes(context, Set.of("WH-1"));
        verifyNoMoreInteractions(mdCatalog);
    }

    @Test
    void singleCodeLookupsTreatNullAndEmptyResponsesAsMissingReferences() {
        when(mdCatalog.itemsByCodes(context, Set.of("MISSING"))).thenReturn(null, Map.of());
        when(mdCatalog.sitesByCodes(context, Set.of("MISSING"))).thenReturn(null, Map.of());
        when(mdCatalog.warehousesByCodes(context, Set.of("MISSING"))).thenReturn(null, Map.of());

        for (int attempt = 0; attempt < 2; attempt++) {
            assertThat(resolver.resolveItemId(context, "MISSING")).isEqualTo(-1L);
            assertThat(resolver.resolveSiteId(context, "MISSING")).isEqualTo(-1L);
            assertThat(resolver.resolveWarehouseId(context, "MISSING")).isEqualTo(-1L);
        }
    }

    @Test
    void singleCodeLookupsDoNotHideSharedApiFailures() {
        IllegalStateException failure = new IllegalStateException("Master Data unavailable");
        when(mdCatalog.itemsByCodes(context, Set.of("ITEM-1"))).thenThrow(failure);
        when(mdCatalog.sitesByCodes(context, Set.of("SITE-1"))).thenThrow(failure);
        when(mdCatalog.warehousesByCodes(context, Set.of("WH-1"))).thenThrow(failure);

        assertThatThrownBy(() -> resolver.resolveItemId(context, "ITEM-1")).isSameAs(failure);
        assertThatThrownBy(() -> resolver.resolveSiteId(context, "SITE-1")).isSameAs(failure);
        assertThatThrownBy(() -> resolver.resolveWarehouseId(context, "WH-1")).isSameAs(failure);
    }

    @Test
    void referenceLookupsTreatNullSharedApiResponsesAsEmptyResults() {
        Set<String> codes = Set.of("MISSING");
        Set<Long> ids = Set.of(999L);

        when(mdCatalog.itemsByCodes(context, codes)).thenReturn(null);
        when(mdCatalog.sitesByCodes(context, codes)).thenReturn(null);
        when(mdCatalog.warehousesByCodes(context, codes)).thenReturn(null);
        when(mdCatalog.itemsByIds(context, ids)).thenReturn(null);
        when(mdCatalog.sitesByIds(context, ids)).thenReturn(null);
        when(mdCatalog.warehousesByIds(context, ids)).thenReturn(null);

        assertThat(resolver.resolveItemIdsByCodes(context, codes)).isEmpty();
        assertThat(resolver.resolveSiteIdsByCodes(context, codes)).isEmpty();
        assertThat(resolver.resolveWarehouseIdsByCodes(context, codes)).isEmpty();
        assertThat(resolver.getItemsMapByIds(context, ids)).isEmpty();
        assertThat(resolver.getSitesMapByIds(context, ids)).isEmpty();
        assertThat(resolver.getWarehousesMapByIds(context, ids)).isEmpty();
    }

    @Test
    void transactionResolutionDoesNotFailWhenReferencesAreMissing() {
        PoTransactionDTO dto = new PoTransactionDTO();
        dto.setItemId(999L);
        dto.setSiteId(999L);
        dto.setWarehouseId(999L);

        when(mdCatalog.itemsByIds(context, Set.of(999L))).thenReturn(null);
        when(mdCatalog.sitesByIds(context, Set.of(999L))).thenReturn(null);
        when(mdCatalog.warehousesByIds(context, Set.of(999L))).thenReturn(null);

        assertThatCode(() -> resolver.resolvePoTransactions(context, List.of(dto)))
                .doesNotThrowAnyException();
        assertThat(dto.getItemId()).isEqualTo(999L);
        assertThat(dto.getSiteId()).isEqualTo(999L);
        assertThat(dto.getWarehouseId()).isEqualTo(999L);
    }
}
