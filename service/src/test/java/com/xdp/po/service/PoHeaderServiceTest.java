package com.xdp.po.service;

import com.xdp.po.integration.InvRefClient;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.ItemPriceBankDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.search.PoHeaderSearch;
import com.xdp.po.factory.PoHeaderExtensionFactory;
import com.xdp.po.integration.SapPoProcess;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.*;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.service.support.WorkflowTxService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.integration.PurchasingIdentityResolver;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class PoHeaderServiceTest {

    @Test
    void adjustReceivingToleranceUpdatesApprovedHeaderAndAllTransactions() {
        PoHeaderRepo poHeaderRepo = mock(PoHeaderRepo.class);
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        PoHeaderService service = newService(poHeaderRepo, poTransactionRepo, mock(RefUsagePoService.class));
        RequestContext context = RequestContext.of(137L, "support-user");
        PoHeader header = PoHeader.builder()
                .id(10L)
                .status(ApplicationConstants.STATUS_APPROVED)
                .toleranceType("limited")
                .build();
        PoTransaction first = PoTransaction.builder()
                .id(101L)
                .quantity(new BigDecimal("100"))
                .data(Map.of("other", "kept"))
                .build();
        PoTransaction second = PoTransaction.builder()
                .id(102L)
                .quantity(new BigDecimal("50"))
                .build();

        when(poHeaderRepo.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(header));
        when(poTransactionRepo.findByCompanyIdAndHeaderId(137L, 10L))
                .thenReturn(Stream.of(first, second));

        Map<String, Object> result = service.adjustReceivingTolerance(
                context, 10L, "over_delivery", new BigDecimal("10")
        );

        assertThat(header.getToleranceType()).isEqualTo("over_delivery");
        assertThat(header.getToleranceRate()).isEqualByComparingTo("10");
        assertThat(result.get("transactionCount")).isEqualTo(2);
        assertThat(first.getData().get("other")).isEqualTo("kept");
        assertThat(MapUtils.getBigDecimal(
                MapUtils.getMap(first.getData(), "toleranceConfig"), "maxQuantity"
        )).isEqualByComparingTo("110");
        assertThat(MapUtils.getBigDecimal(
                MapUtils.getMap(second.getData(), "toleranceConfig"), "maxQuantity"
        )).isEqualByComparingTo("55");
        verify(poHeaderRepo).save(header);
        verify(poTransactionRepo).saveAll(List.of(first, second));
    }

    @Test
    void adjustReceivingToleranceAllowsDraftHeader() {
        PoHeaderRepo poHeaderRepo = mock(PoHeaderRepo.class);
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        PoHeaderService service = newService(poHeaderRepo, poTransactionRepo, mock(RefUsagePoService.class));
        PoHeader header = PoHeader.builder()
                .id(10L)
                .status(ApplicationConstants.STATUS_NEW)
                .build();

        when(poHeaderRepo.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(header));

        service.adjustReceivingTolerance(
                RequestContext.of(137L, "support-user"), 10L, "limited", null
        );

        assertThat(header.getToleranceType()).isEqualTo("limited");
        assertThat(header.getToleranceRate()).isNull();
        verify(poHeaderRepo).save(header);
    }

    @Test
    void getPoHeadersForReqGrLoadsTransactionsAndRemainingUsageOnceForAllHeaders() {
        PoHeaderRepo poHeaderRepo = mock(PoHeaderRepo.class);
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        RefUsagePoService refUsagePoService = mock(RefUsagePoService.class);
        PoHeaderService service = newService(poHeaderRepo, poTransactionRepo, refUsagePoService);
        RequestContext context = RequestContext.of(1L, "tester");
        PoHeaderDTO first = PoHeaderDTO.builder().id(10L).code("PO-010").build();
        PoHeaderDTO second = PoHeaderDTO.builder().id(20L).code("PO-020").build();
        PoTransactionDTO firstLine = PoTransactionDTO.builder().id(101L).headerId(10L).build();
        PoTransactionDTO secondLine = PoTransactionDTO.builder().id(201L).headerId(20L).build();

        when(poHeaderRepo.findPoHeadersForReqGr(
                1L, "#", Set.of("#"), Set.of("#"), Pageable.unpaged()
        )).thenReturn(new PageImpl<>(List.of(first, second)));
        when(poTransactionRepo.findPoTransactionsForReqGrByHeaderIds(1L, Set.of(10L, 20L)))
                .thenReturn(List.of(firstLine, secondLine));
        when(refUsagePoService.applyPoReqGrRemaining(
                context, List.of(firstLine, secondLine)
        )).thenReturn(Set.of(201L));

        Page<PoHeaderDTO> result = service.getPoHeadersForReqGr(
                context, new PoHeaderSearch(), PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).containsExactly(second);
        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(poTransactionRepo, times(1))
                .findPoTransactionsForReqGrByHeaderIds(1L, Set.of(10L, 20L));
        verify(refUsagePoService, times(1))
                .applyPoReqGrRemaining(context, List.of(firstLine, secondLine));
        verify(poTransactionRepo, never()).findPoTransactionsForReqGr(anyLong(), anyLong());
    }

    @Test
    void getPoHeadersForReqGrSkipsBatchQueriesWhenThereAreNoCandidates() {
        PoHeaderRepo poHeaderRepo = mock(PoHeaderRepo.class);
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        RefUsagePoService refUsagePoService = mock(RefUsagePoService.class);
        PoHeaderService service = newService(poHeaderRepo, poTransactionRepo, refUsagePoService);

        when(poHeaderRepo.findPoHeadersForReqGr(
                1L, "#", Set.of("#"), Set.of("#"), Pageable.unpaged()
        )).thenReturn(Page.empty());

        Page<PoHeaderDTO> result = service.getPoHeadersForReqGr(
                RequestContext.of(1L, "tester"), new PoHeaderSearch(), PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
        verifyNoInteractions(poTransactionRepo, refUsagePoService);
    }

    @Test
    void priceBankReceivesResolvedItemIdsInOneCallAfterCollectingPoLines() {
        PoHeaderService service = newService(mock(PoHeaderRepo.class), mock(PoTransactionRepo.class),
                mock(RefUsagePoService.class));
        ItemPriceBankService priceBankService = mock(ItemPriceBankService.class);
        ReflectionTestUtils.setField(service, "itemPriceBankService", priceBankService);
        RequestContext context = RequestContext.of(137L, "price-test");
        PoHeader header = PoHeader.builder().id(100L).supplier("SUP-1").build();
        List<PoTransactionDTO> lines = List.of(
                PoTransactionDTO.builder().itemId(10L).itemCode("ITEM-1").unitCost(BigDecimal.TEN).unit("EA").build(),
                PoTransactionDTO.builder().itemId(20L).itemCode("ITEM-2").unitCost(BigDecimal.ONE).unit("KG").build());

        ReflectionTestUtils.invokeMethod(service, "processItemPriceBank", context, header, lines);

        verify(priceBankService).create(eq(context), eq(100L), argThat(request -> {
            Map<String, ItemPriceBankDTO> prices = request.get("SUP-1");
            assertThat(prices).hasSize(2);
            assertThat(prices.get("ITEM-1").getItemId()).isEqualTo(10L);
            assertThat(prices.get("ITEM-2").getItemId()).isEqualTo(20L);
            assertThat(prices.get("ITEM-1").getUnitCost()).isEqualByComparingTo("10");
            assertThat(prices.get("ITEM-2").getUnit()).isEqualTo("KG");
            return true;
        }));
        verifyNoMoreInteractions(priceBankService);
    }

    private PoHeaderService newService(
            PoHeaderRepo poHeaderRepo,
            PoTransactionRepo poTransactionRepo,
            RefUsagePoService refUsagePoService
    ) {
        return new PoHeaderService(
                mock(PrHeaderRepo.class),
                mock(PurchasingIdentityResolver.class),
                poHeaderRepo,
                mock(InvRefClient.class),
                poTransactionRepo,
                mock(GrTransactionRepo.class),
                mock(PrTransactionRepo.class),
                mock(PriceListHeaderRepo.class),
                mock(RefUsageRepo.class),
                refUsagePoService,
                mock(WorkflowTxService.class),
                mock(LogSyncDataService.class),
                mock(SupportService.class),
                mock(ItemPriceBankService.class),
                mock(UserService.class),
                mock(WorkflowService.class),
                mock(SapPoProcess.class),
                mock(WorkflowApi.class),
                mock(PoHeaderExtensionFactory.class),
                mock(EntityReferenceResolver.class),
                mock(PoPrAmountUsageService.class),
                mock(MdPoCatalog.class)
        );
    }
}
