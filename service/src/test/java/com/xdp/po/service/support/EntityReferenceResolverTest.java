package com.xdp.po.service.support;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedSiteAPI;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EntityReferenceResolverTest {

    private final ItemClient itemClient = mock(ItemClient.class);
    private final SiteClient siteClient = mock(SiteClient.class);
    private final WarehouseClient warehouseClient = mock(WarehouseClient.class);
    private final SharedItemAPI sharedItemAPI = mock(SharedItemAPI.class);
    private final SharedSiteAPI sharedSiteAPI = mock(SharedSiteAPI.class);
    private final SharedWarehouseAPI sharedWarehouseAPI = mock(SharedWarehouseAPI.class);
    private final EntityReferenceResolver resolver = new EntityReferenceResolver(
            itemClient, siteClient, warehouseClient,
            sharedItemAPI, sharedSiteAPI, sharedWarehouseAPI
    );
    private final RequestContext context = mock(RequestContext.class);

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
