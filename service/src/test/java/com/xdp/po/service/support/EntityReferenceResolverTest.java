package com.xdp.po.service.support;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedSiteAPI;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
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

    private final SharedItemAPI sharedItemAPI = mock(SharedItemAPI.class);
    private final SharedSiteAPI sharedSiteAPI = mock(SharedSiteAPI.class);
    private final SharedWarehouseAPI sharedWarehouseAPI = mock(SharedWarehouseAPI.class);
    private final EntityReferenceResolver resolver = new EntityReferenceResolver(
            sharedItemAPI, sharedSiteAPI, sharedWarehouseAPI
    );
    private final RequestContext context = mock(RequestContext.class);

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "#"})
    void singleCodeLookupsSkipMissingCodes(String code) {
        assertThat(resolver.resolveItemId(context, code)).isEqualTo(-1L);
        assertThat(resolver.resolveSiteId(context, code)).isEqualTo(-1L);
        assertThat(resolver.resolveWarehouseId(context, code)).isEqualTo(-1L);

        verifyNoInteractions(sharedItemAPI, sharedSiteAPI, sharedWarehouseAPI);
    }

    @Test
    void singleCodeLookupsUseSharedFindApiWithOriginalContext() {
        when(sharedItemAPI.findByCodes(context, Set.of("ITEM-1")))
                .thenReturn(List.of(ItemDTO.builder().id(10L).code("ITEM-1").build()));
        when(sharedSiteAPI.findByCodes(context, Set.of("SITE-1")))
                .thenReturn(List.of(SiteDTO.builder().id(20L).code("SITE-1").build()));
        when(sharedWarehouseAPI.findByCodes(context, Set.of("WH-1")))
                .thenReturn(List.of(WarehouseDTO.builder().id(30L).code("WH-1").build()));

        assertThat(resolver.resolveItemId(context, "ITEM-1")).isEqualTo(10L);
        assertThat(resolver.resolveSiteId(context, "SITE-1")).isEqualTo(20L);
        assertThat(resolver.resolveWarehouseId(context, "WH-1")).isEqualTo(30L);

        verify(sharedItemAPI).findByCodes(context, Set.of("ITEM-1"));
        verify(sharedSiteAPI).findByCodes(context, Set.of("SITE-1"));
        verify(sharedWarehouseAPI).findByCodes(context, Set.of("WH-1"));
        verifyNoMoreInteractions(sharedItemAPI, sharedSiteAPI, sharedWarehouseAPI);
    }

    @Test
    void singleCodeLookupsTreatNullAndEmptyResponsesAsMissingReferences() {
        when(sharedItemAPI.findByCodes(context, Set.of("MISSING"))).thenReturn(null, List.of());
        when(sharedSiteAPI.findByCodes(context, Set.of("MISSING"))).thenReturn(null, List.of());
        when(sharedWarehouseAPI.findByCodes(context, Set.of("MISSING"))).thenReturn(null, List.of());

        for (int attempt = 0; attempt < 2; attempt++) {
            assertThat(resolver.resolveItemId(context, "MISSING")).isEqualTo(-1L);
            assertThat(resolver.resolveSiteId(context, "MISSING")).isEqualTo(-1L);
            assertThat(resolver.resolveWarehouseId(context, "MISSING")).isEqualTo(-1L);
        }
    }

    @Test
    void singleCodeLookupsDoNotHideSharedApiFailures() {
        IllegalStateException failure = new IllegalStateException("Inventory unavailable");
        when(sharedItemAPI.findByCodes(context, Set.of("ITEM-1"))).thenThrow(failure);
        when(sharedSiteAPI.findByCodes(context, Set.of("SITE-1"))).thenThrow(failure);
        when(sharedWarehouseAPI.findByCodes(context, Set.of("WH-1"))).thenThrow(failure);

        assertThatThrownBy(() -> resolver.resolveItemId(context, "ITEM-1")).isSameAs(failure);
        assertThatThrownBy(() -> resolver.resolveSiteId(context, "SITE-1")).isSameAs(failure);
        assertThatThrownBy(() -> resolver.resolveWarehouseId(context, "WH-1")).isSameAs(failure);
    }

    @Test
    void referenceLookupsTreatNullSharedApiResponsesAsEmptyResults() {
        Set<String> codes = Set.of("MISSING");
        Set<Long> ids = Set.of(999L);

        when(sharedItemAPI.getMapByCodes(context, codes)).thenReturn(null);
        when(sharedSiteAPI.getMapByCodes(context, codes)).thenReturn(null);
        when(sharedWarehouseAPI.getMapByCodes(context, codes)).thenReturn(null);
        when(sharedItemAPI.findMapByIds(context, ids)).thenReturn(null);
        when(sharedSiteAPI.getMapByIds(context, ids)).thenReturn(null);
        when(sharedWarehouseAPI.getMapByIds(context, ids)).thenReturn(null);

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

        when(sharedItemAPI.findMapByIds(context, Set.of(999L))).thenReturn(null);
        when(sharedSiteAPI.getMapByIds(context, Set.of(999L))).thenReturn(null);
        when(sharedWarehouseAPI.getMapByIds(context, Set.of(999L))).thenReturn(null);

        assertThatCode(() -> resolver.resolvePoTransactions(context, List.of(dto)))
                .doesNotThrowAnyException();
        assertThat(dto.getItemId()).isEqualTo(999L);
        assertThat(dto.getSiteId()).isEqualTo(999L);
        assertThat(dto.getWarehouseId()).isEqualTo(999L);
    }
}
