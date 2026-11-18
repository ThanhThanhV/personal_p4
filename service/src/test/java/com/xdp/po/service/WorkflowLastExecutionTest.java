package com.xdp.po.service;

import com.xdp.po.integration.PurchasingIdentityResolver;

import com.xdp.po.integration.InvRefClient;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.shared.TransactionTypeSharedService;
import com.xdp.po.factory.PoHeaderExtensionFactory;
import com.xdp.po.integration.InventoryProcess;
import com.xdp.po.integration.SapPoProcess;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.*;
import com.xdp.po.repository.*;
import com.xdp.po.service.base.BaseRefUsageService;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.service.support.WorkflowTxService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WorkflowLastExecutionTest {

    private static final long COMPANY_ID = 1L;

    private static final long HEADER_ID = 10L;

    private static final RequestContext CONTEXT = RequestContext.of(COMPANY_ID, "tester");

    @Test
    void prStartsWorkflowAfterLocalDataAndCompensatesFmWhenWorkflowFails() {
        PrHeaderRepo headerRepo = mock(PrHeaderRepo.class);
        PrTransactionRepo transactionRepo = mock(PrTransactionRepo.class);
        SupportService supportService = mock(SupportService.class);
        WorkflowService workflowService = mock(WorkflowService.class);
        FmHandlerRegistry fmRegistry = fmRegistry();
        PrHeader header = PrHeader.builder()
                .id(HEADER_ID).code("PR-010").name("PR 10")
                .status(ApplicationConstants.STATUS_NEW)
                .requestDate(Instant.now()).totalAmount(BigDecimal.TEN)
                .build();

        when(headerRepo.findByCompanyIdAndId(COMPANY_ID, HEADER_ID)).thenReturn(Optional.of(header));
        when(transactionRepo.findByCompanyIdAndHeaderId(COMPANY_ID, HEADER_ID))
                .thenReturn(Stream.of(PrTransaction.builder().id(101L).build()));
        doThrow(new IllegalStateException("workflow failed")).when(workflowService).startRequest(
                eq(CONTEXT), eq(HEADER_ID), anyString(), eq("PR"), eq("PR 10"), anyMap());

        PrHeaderService service = new PrHeaderService(mock(PurchasingIdentityResolver.class),
                headerRepo, transactionRepo, mock(PoTransactionRepo.class), supportService,
                mock(EntityReferenceResolver.class), workflowService, mock(WorkflowTxService.class), mock(WorkflowApi.class), mock(UserService.class),
                mock(NoticeFailureLogService.class)
        ) {
            @Override
            protected FmHandlerRegistry getFmHandlerRegistry() {
                return fmRegistry;
            }
        };

        assertThatThrownBy(() -> service.startRequest(CONTEXT, HEADER_ID))
                .isInstanceOf(BusinessException.class);

        InOrder order = inOrder(fmRegistry, headerRepo, transactionRepo, workflowService);
        order.verify(fmRegistry).createData(CONTEXT, "PR", HEADER_ID, ApplicationConstants.STATUS_PENDING);
        order.verify(headerRepo).saveAndFlush(header);
        order.verify(transactionRepo).updateStatus(COMPANY_ID, HEADER_ID, ApplicationConstants.STATUS_PENDING);
        order.verify(workflowService).startRequest(
                eq(CONTEXT), eq(HEADER_ID), anyString(), eq("PR"), eq("PR 10"), anyMap());
        order.verify(workflowService).cancelRequest(eq(CONTEXT), eq(HEADER_ID), anyString(), eq("PR"));
        order.verify(fmRegistry).deleteData(CONTEXT, "PR", HEADER_ID);
    }

    @Test
    void poStartsWorkflowAfterAllLocalDataAndCompensatesFmWhenWorkflowFails() {
        PrHeaderRepo prHeaderRepo = mock(PrHeaderRepo.class);
        PoHeaderRepo headerRepo = mock(PoHeaderRepo.class);
        PoTransactionRepo transactionRepo = mock(PoTransactionRepo.class);
        WorkflowService workflowService = mock(WorkflowService.class);
        FmHandlerRegistry fmRegistry = fmRegistry();
        PoHeader header = PoHeader.builder()
                .id(HEADER_ID).code("PO-010").name("PO 10").transType("PO")
                .supplier("SUP-01").status(ApplicationConstants.STATUS_NEW)
                .orderDate(Instant.now()).totalAmount(BigDecimal.TEN)
                .build();
        PoTransaction transaction = PoTransaction.builder().id(101L).headerId(HEADER_ID).build();

        when(headerRepo.findByCompanyIdAndId(COMPANY_ID, HEADER_ID)).thenReturn(Optional.of(header));
        when(transactionRepo.findByCompanyIdAndHeaderId(COMPANY_ID, HEADER_ID))
                .thenReturn(Stream.of(transaction));
        doThrow(new IllegalStateException("workflow failed")).when(workflowService).startRequest(
                eq(CONTEXT), eq(HEADER_ID), anyString(), eq("PO"), eq("PO 10"), anyMap());

        PoHeaderService service = spy(new PoHeaderService(
                prHeaderRepo, mock(PurchasingIdentityResolver.class), headerRepo, mock(InvRefClient.class), transactionRepo, mock(GrTransactionRepo.class),
                mock(PrTransactionRepo.class), mock(PriceListHeaderRepo.class), mock(RefUsageRepo.class),
                mock(RefUsagePoService.class), mock(WorkflowTxService.class), mock(LogSyncDataService.class), mock(SupportService.class),
                mock(ItemPriceBankService.class), mock(UserService.class), workflowService,
                mock(SapPoProcess.class), mock(WorkflowApi.class),
                mock(PoHeaderExtensionFactory.class), mock(EntityReferenceResolver.class),
                mock(PoPrAmountUsageService.class), mock(MdPoCatalog.class)
        ) {
            @Override
            protected FmHandlerRegistry getFmHandlerRegistry() {
                return fmRegistry;
            }
        });
        doReturn(Collections.<Long, List<InfoMessageDTO>>emptyMap()).when(service).handleRefUsage(
                any(), anyString(), anyString(), anyLong(), any(BaseRefUsageService.ActionType.class), eq(false));

        assertThatThrownBy(() -> service.startRequest(CONTEXT, HEADER_ID))
                .isInstanceOf(BusinessException.class);

        InOrder order = inOrder(fmRegistry, headerRepo, transactionRepo, prHeaderRepo, workflowService);
        order.verify(fmRegistry).createData(CONTEXT, "PO", HEADER_ID, ApplicationConstants.STATUS_PENDING);
        order.verify(headerRepo).saveAndFlush(header);
        order.verify(transactionRepo).updateStatus(COMPANY_ID, HEADER_ID, ApplicationConstants.STATUS_PENDING);
        order.verify(prHeaderRepo).updateRequestStatusPartialByRefUsage(COMPANY_ID, "PO-010");
        order.verify(workflowService).startRequest(
                eq(CONTEXT), eq(HEADER_ID), anyString(), eq("PO"), eq("PO 10"), anyMap());
        order.verify(workflowService).cancelRequest(eq(CONTEXT), eq(HEADER_ID), anyString(), eq("PO"));
        order.verify(fmRegistry).deleteData(CONTEXT, "PO", HEADER_ID);
        verify(service).handleRefUsage(
                CONTEXT, "PO", "PO-010", HEADER_ID, BaseRefUsageService.ActionType.CANCEL, false);
    }

    @Test
    void grStartsWorkflowAfterAllLocalDataAndCompensatesFmWhenWorkflowFails() {
        GrHeaderRepo headerRepo = mock(GrHeaderRepo.class);
        GrTransactionRepo transactionRepo = mock(GrTransactionRepo.class);
        WorkflowService workflowService = mock(WorkflowService.class);
        FmHandlerRegistry fmRegistry = fmRegistry();
        GrHeader header = GrHeader.builder()
                .id(HEADER_ID).code("GR-010").name("GR 10").transType("GR")
                .status(ApplicationConstants.STATUS_NEW).transDate(Instant.now())
                .totalAmount(BigDecimal.TEN).build();
        GrTransaction transaction = GrTransaction.builder().id(101L).headerId(HEADER_ID).build();

        when(headerRepo.findByCompanyIdAndId(COMPANY_ID, HEADER_ID)).thenReturn(Optional.of(header));
        when(transactionRepo.findByCompanyIdAndHeaderId(COMPANY_ID, HEADER_ID))
                .thenAnswer(ignored -> Stream.of(transaction));
        doThrow(new IllegalStateException("workflow failed")).when(workflowService).startRequest(
                eq(CONTEXT), eq(HEADER_ID), anyString(), eq("GR"), eq("GR 10"), anyMap());

        GrInvSyncConfigService configs = mock(GrInvSyncConfigService.class);
        when(configs.effective(CONTEXT, null)).thenReturn(new com.xdp.po.dto.GrInvSyncModeDTO(
                false, CONTEXT.getRequestTime(), 10L));
        GrHeaderService service = spy(new GrHeaderService(
                mock(PoHeaderRepo.class), mock(PurchasingIdentityResolver.class), headerRepo, transactionRepo, mock(PoTransactionRepo.class),
                mock(RefUsageRepo.class), mock(RefUsagePoService.class), mock(LogSyncDataService.class), mock(SupportService.class),
                workflowService, mock(TransactionTypeSharedService.class), mock(InventoryProcess.class),
                configs, mock(GrReceiptExpiryService.class), mock(GrStockLimitService.class),
                mock(EntityReferenceResolver.class),
                mock(SharedItemWarehouseAPI.class), mock(MdPoCatalog.class), mock(InvRefClient.class),
                mock(ExecuteCrmMdService.class)
        ) {
            @Override
            protected FmHandlerRegistry getFmHandlerRegistry() {
                return fmRegistry;
            }
        });
        doReturn(Collections.<Long, List<InfoMessageDTO>>emptyMap()).when(service).handleRefUsage(
                any(), anyString(), anyString(), anyLong(), any(BaseRefUsageService.ActionType.class), eq(false));

        assertThatThrownBy(() -> service.startRequest(CONTEXT, HEADER_ID))
                .isInstanceOf(BusinessException.class);

        InOrder order = inOrder(fmRegistry, headerRepo, transactionRepo, workflowService);
        order.verify(fmRegistry).createData(CONTEXT, "GR", HEADER_ID, ApplicationConstants.STATUS_PENDING);
        order.verify(headerRepo).saveAndFlush(header);
        order.verify(transactionRepo).updateStatus(COMPANY_ID, HEADER_ID, ApplicationConstants.STATUS_PENDING);
        order.verify(workflowService).startRequest(
                eq(CONTEXT), eq(HEADER_ID), anyString(), eq("GR"), eq("GR 10"), anyMap());
        order.verify(workflowService).cancelRequest(eq(CONTEXT), eq(HEADER_ID), anyString(), eq("GR"));
        order.verify(fmRegistry).deleteData(CONTEXT, "GR", HEADER_ID);
        verify(service).handleRefUsage(
                CONTEXT, "GR", "GR-010", HEADER_ID, BaseRefUsageService.ActionType.CANCEL, false);
    }

    private FmHandlerRegistry fmRegistry() {
        FmHandlerRegistry registry = mock(FmHandlerRegistry.class);
        when(registry.createData(any(), anyString(), anyLong(), anyInt()))
                .thenReturn(FMResponse.builder().checkFM(true).build());
        return registry;
    }
}
