package com.xdp.po.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.custom.GrInvRefRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedSiteAPI;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_po.sdk.dto.GrInvLineDTO;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Kiem tra du lieu master qua resolver va mapper SDK that; khong mo DB. */
class GrInvRefMetadataTest {

    @Test
    void linesGiuIDCodeNameQuaSDKVaKhongDoiPhanTrangSoLuong() {
        RequestContext context = RequestContext.of(137L, "tester");
        GrInvRefRepo repo = mock(GrInvRefRepo.class);
        SharedItemAPI items = mock(SharedItemAPI.class);
        SharedSiteAPI sites = mock(SharedSiteAPI.class);
        SharedWarehouseAPI warehouses = mock(SharedWarehouseAPI.class);
        EntityReferenceResolver resolver = new EntityReferenceResolver(
                mock(ItemClient.class), mock(SiteClient.class), mock(WarehouseClient.class),
                items, sites, warehouses);
        GrInvRefService service = new GrInvRefService(repo, items, resolver);
        GrInvRefSearch request = new GrInvRefSearch();
        request.setGrCode("GR-1");
        PageRequest page = PageRequest.of(0, 20);
        Map<GrInvRefRepo.UnitKey, BigDecimal> rates = Map.of(
                new GrInvRefRepo.UnitKey(20L, "EA"), BigDecimal.ONE);
        when(repo.units(137L, request)).thenReturn(rates.keySet());
        when(repo.lines(137L, request, rates, page)).thenReturn(new PageImpl<>(List.of(
                new GrInvRefRepo.Balance(10L, "GR-1", new BigDecimal("6"),
                        BigDecimal.ONE, new BigDecimal("3"))), page, 25));
        when(repo.transactions(137L, Set.of(10L))).thenReturn(List.of(GrTransaction.builder()
                .id(10L).headerId(1L).itemId(20L).siteId(30L).warehouseId(40L)
                .quantity(BigDecimal.TEN).unit("EA").location("BIN-1").build()));
        when(items.findMapByIds(context, Set.of(20L))).thenReturn(Map.of(20L,
                ItemDTO.builder().id(20L).code("ITEM-1").name("Hang mau").build()));
        when(sites.getMapByIds(context, Set.of(30L))).thenReturn(Map.of(30L,
                SiteDTO.builder().id(30L).code("SITE-1").name("Nha may 1").build()));
        when(warehouses.getMapByIds(context, Set.of(40L))).thenReturn(Map.of(40L,
                WarehouseDTO.builder().id(40L).code("WH-1").name("Kho 1").build()));

        Page<GrInvLineDTO> result = service.lines(context, request, page);
        JsonNode source = new ObjectMapper().valueToTree(result.getContent().getFirst().source());
        assertThat(source.path("itemId").asLong()).isEqualTo(20);
        assertThat(source.path("itemCode").asText()).isEqualTo("ITEM-1");
        assertThat(source.path("itemName").asText()).isEqualTo("Hang mau");
        assertThat(source.path("siteId").asLong()).isEqualTo(30);
        assertThat(source.path("siteCode").asText()).isEqualTo("SITE-1");
        assertThat(source.path("siteName").asText()).isEqualTo("Nha may 1");
        assertThat(source.path("warehouseId").asLong()).isEqualTo(40);
        assertThat(source.path("warehouseCode").asText()).isEqualTo("WH-1");
        assertThat(source.path("warehouseName").asText()).isEqualTo("Kho 1");
        assertThat(source.path("location").asText()).isEqualTo("BIN-1");
        assertThat(result.getTotalElements()).isEqualTo(25);
        assertThat(result.getContent().getFirst().availableQuantity()).isEqualByComparingTo("3");
        verify(items).findMapByIds(context, Set.of(20L));
        verify(sites).getMapByIds(context, Set.of(30L));
        verify(warehouses).getMapByIds(context, Set.of(40L));
    }
}
