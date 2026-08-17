package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PrHeaderSupportServiceTest {

    @Test
    void sendRequestWithoutWorkflowStillCreatesFmAndUpdatesPendingStatus() {
        PrHeaderRepo headerRepo = mock(PrHeaderRepo.class);
        PrTransactionRepo transactionRepo = mock(PrTransactionRepo.class);
        SupportService supportService = mock(SupportService.class);
        WorkflowService workflowService = mock(WorkflowService.class);
        FmHandlerRegistry fmHandlerRegistry = mock(FmHandlerRegistry.class);
        PrHeaderService service = org.mockito.Mockito.spy(new PrHeaderService(
                headerRepo,
                transactionRepo,
                mock(com.xdp.po.repository.PoTransactionRepo.class),
                supportService,
                mock(EntityReferenceResolver.class),
                workflowService,
                mock(WorkflowApi.class),
                mock(UserService.class)
        ));
        RequestContext context = RequestContext.of(137L, "support-user");
        PrHeader entity = PrHeader.builder()
                .id(101L)
                .name("PR support")
                .requestDate(Instant.now())
                .status(ApplicationConstants.STATUS_NEW)
                .build();
        FMResponse expected = FMResponse.builder().checkFM(true).build();

        when(headerRepo.findByCompanyIdAndId(137L, 101L)).thenReturn(Optional.of(entity));
        when(transactionRepo.findByCompanyIdAndHeaderId(137L, 101L))
                .thenReturn(Stream.of(mock(PrTransaction.class)));
        when(fmHandlerRegistry.createData(
                context,
                ApplicationConstants.BusinessType.PR.getValue(),
                101L,
                ApplicationConstants.STATUS_PENDING
        )).thenReturn(expected);
        doReturn(fmHandlerRegistry).when(service).getFmHandlerRegistry();

        FMResponse result = service.sendRequestWithoutWorkflow(context, 101L);

        assertThat(result).isSameAs(expected);
        assertThat(entity.getStatus()).isEqualTo(ApplicationConstants.STATUS_PENDING);
        verify(fmHandlerRegistry).createData(
                context,
                ApplicationConstants.BusinessType.PR.getValue(),
                101L,
                ApplicationConstants.STATUS_PENDING
        );
        verify(headerRepo).save(entity);
        verify(transactionRepo).updateStatus(137L, 101L, ApplicationConstants.STATUS_PENDING);
        verifyNoInteractions(workflowService);
    }
}
