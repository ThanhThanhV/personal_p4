package com.xdp.po.service;

import com.xdp.po.integration.PurchasingIdentityResolver;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.service.support.WorkflowTxService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PrHeaderSupportServiceTest {

    @Test
    void adjustPurchaseTypeUpdatesOnlyRequestedPrAndAuditFields() {
        PrHeaderRepo headerRepo = mock(PrHeaderRepo.class);
        PrHeaderService service = newService(headerRepo);
        RequestContext context = RequestContext.of(137L, "support-user");
        PrHeader entity = PrHeader.builder()
                .id(101L)
                .purchaseType("decentralized")
                .build();
        when(headerRepo.findByCompanyIdAndId(137L, 101L)).thenReturn(Optional.of(entity));

        java.util.Map<String, Object> result = service.adjustPurchaseType(context, 101L, " CENTRALIZED ");

        assertThat(entity.getPurchaseType()).isEqualTo("centralized");
        assertThat(entity.getUpdateBy()).isEqualTo("support-user");
        assertThat(entity.getModifiedDate()).isEqualTo(context.getRequestTime());
        assertThat(result).containsEntry("id", 101L)
                .containsEntry("type", "PR")
                .containsEntry("purchaseType", "centralized");
        verify(headerRepo).save(entity);
    }

    @Test
    void adjustPurchaseTypeRejectsUnsupportedValueWithoutSaving() {
        PrHeaderRepo headerRepo = mock(PrHeaderRepo.class);
        PrHeaderService service = newService(headerRepo);
        PrHeader entity = PrHeader.builder().id(101L).build();
        when(headerRepo.findByCompanyIdAndId(137L, 101L)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.adjustPurchaseType(
                RequestContext.of(137L, "support-user"), 101L, "other"
        )).isInstanceOf(com.xdp.lib.exceptions.BusinessException.class);

        verify(headerRepo, org.mockito.Mockito.never()).save(entity);
    }

    private PrHeaderService newService(PrHeaderRepo headerRepo) {
        return new PrHeaderService(mock(PurchasingIdentityResolver.class),
                headerRepo,
                mock(PrTransactionRepo.class),
                mock(PoTransactionRepo.class),
                mock(SupportService.class),
                mock(EntityReferenceResolver.class),
                mock(WorkflowService.class),
                mock(WorkflowTxService.class),
                mock(WorkflowApi.class),
                mock(UserService.class), mock(NoticeFailureLogService.class)
        );
    }

    @Test
    void cancelSupportRequestWithoutWorkflowStillRollsBackBusinessDataAndFm() {
        PrHeaderRepo headerRepo = mock(PrHeaderRepo.class);
        PrTransactionRepo transactionRepo = mock(PrTransactionRepo.class);
        PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
        WorkflowService workflowService = mock(WorkflowService.class);
        FmHandlerRegistry fmHandlerRegistry = mock(FmHandlerRegistry.class);
        PrHeaderService service = org.mockito.Mockito.spy(new PrHeaderService(mock(PurchasingIdentityResolver.class),
                headerRepo,
                transactionRepo,
                poTransactionRepo,
                mock(SupportService.class),
                mock(EntityReferenceResolver.class),
                workflowService,
                mock(WorkflowTxService.class),
                mock(WorkflowApi.class),
                mock(UserService.class), mock(NoticeFailureLogService.class)
        ));
        RequestContext context = RequestContext.of(137L, "support-user");
        PrHeader entity = PrHeader.builder()
                .id(101L)
                .code("PR-101")
                .status(ApplicationConstants.STATUS_APPROVED)
                .build();
        PrTransaction transaction = PrTransaction.builder().id(1001L).build();
        FMResponse expected = FMResponse.builder().checkFM(true).build();
        WorkflowRequest request = WorkflowRequest.builder().rootId(101L).build();

        when(headerRepo.findByCompanyIdAndId(137L, 101L)).thenReturn(Optional.of(entity));
        when(transactionRepo.findByCompanyIdAndHeaderId(137L, 101L))
                .thenReturn(Stream.of(transaction));
        when(poTransactionRepo.existsActiveReferenceToPr(137L, java.util.Set.of(1001L), "PR-101"))
                .thenReturn(false);
        when(fmHandlerRegistry.changeStatusData(
                context,
                ApplicationConstants.BusinessType.PR.getValue(),
                101L,
                ApplicationConstants.STATUS_CANCELLED
        )).thenReturn(expected);
        doReturn(fmHandlerRegistry).when(service).getFmHandlerRegistry();

        FMResponse result = service.cancelSupportRequest(context, request, false);

        assertThat(result).isSameAs(expected);
        assertThat(entity.getStatus()).isEqualTo(ApplicationConstants.STATUS_CANCELLED);
        verify(headerRepo).save(entity);
        verify(transactionRepo).updateStatus(137L, 101L, ApplicationConstants.STATUS_CANCELLED);
        verify(fmHandlerRegistry).changeStatusData(
                context,
                ApplicationConstants.BusinessType.PR.getValue(),
                101L,
                ApplicationConstants.STATUS_CANCELLED
        );
        verifyNoInteractions(workflowService);
    }

    @Test
    void sendRequestWithoutWorkflowStillCreatesFmAndUpdatesPendingStatus() {
        PrHeaderRepo headerRepo = mock(PrHeaderRepo.class);
        PrTransactionRepo transactionRepo = mock(PrTransactionRepo.class);
        SupportService supportService = mock(SupportService.class);
        WorkflowService workflowService = mock(WorkflowService.class);
        FmHandlerRegistry fmHandlerRegistry = mock(FmHandlerRegistry.class);
        PrHeaderService service = org.mockito.Mockito.spy(new PrHeaderService(mock(PurchasingIdentityResolver.class),
                headerRepo,
                transactionRepo,
                mock(com.xdp.po.repository.PoTransactionRepo.class),
                supportService,
                mock(EntityReferenceResolver.class),
                workflowService,
                mock(WorkflowTxService.class),
                mock(WorkflowApi.class),
                mock(UserService.class), mock(NoticeFailureLogService.class)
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
        verify(headerRepo).saveAndFlush(entity);
        verify(transactionRepo).updateStatus(137L, 101L, ApplicationConstants.STATUS_PENDING);
        verifyNoInteractions(workflowService);
    }
}
