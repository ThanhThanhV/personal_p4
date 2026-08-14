package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.search.PoHeaderSearch;
import com.xdp.po.factory.PoHeaderExtensionFactory;
import com.xdp.po.integration.SapPoProcess;
import com.xdp.po.repository.*;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class PoHeaderServiceTest {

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

    private PoHeaderService newService(
            PoHeaderRepo poHeaderRepo,
            PoTransactionRepo poTransactionRepo,
            RefUsagePoService refUsagePoService
    ) {
        return new PoHeaderService(
                mock(PrHeaderRepo.class),
                poHeaderRepo,
                poTransactionRepo,
                mock(GrTransactionRepo.class),
                mock(PrTransactionRepo.class),
                mock(PriceListHeaderRepo.class),
                mock(RefUsageRepo.class),
                refUsagePoService,
                mock(LogSyncDataService.class),
                mock(SupportService.class),
                mock(ItemPriceBankService.class),
                mock(UserService.class),
                mock(WorkflowService.class),
                mock(SapPoProcess.class),
                mock(WorkflowApi.class),
                mock(ItemClient.class),
                mock(PoHeaderExtensionFactory.class),
                mock(EntityReferenceResolver.class),
                mock(PoPrAmountUsageService.class),
                mock(SharedItemAPI.class)
        );
    }
}
