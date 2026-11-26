package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import jakarta.persistence.EntityManager;
import com.xdp.lib.utils.StaticContextAccessor;
import org.mockito.MockedStatic;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;

import java.time.Instant;

import com.xdp.po.dto.GrInventoryProgressDTO;
import com.xdp.po.integration.InvRefClient;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import org.springframework.beans.BeanUtils;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.function.Supplier;

import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.LogSyncDataRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.util.List;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GrInventoryProgressServiceTest {
    @Mock
    GrHeaderRepo headers;
    @Mock
    GrTransactionRepo transactions;
    @Mock
    InvRefClient inventory;
    @Mock
    MdPoCatalog catalog;
    @Mock
    ObjectProvider<FmHandlerRegistry> fm;
    @Mock
    FmHandlerRegistry registry;
    @Mock
    LogSyncDataService logs;
    @Mock
    LogSyncDataRepo logRepo;
    @Mock
    EntityManager entityManager;
    @Mock
    PoHeaderRepo orders;
    @Mock
    RedisLockService locks;
    @Mock
    GrHeaderCustomRepo writer;
    GrInventoryProgressService service;
    final RequestContext context = RequestContext.of(137L, "tester");
    GrHeader header;

    @BeforeEach
    void setup() {
        service = new GrInventoryProgressService(headers, transactions, inventory, catalog, fm, logs, logRepo,
                locks, writer, new TestTransactionManager(), orders, entityManager);
        lenient().when(locks.executeInventoryProgress(anyLong(), anyString(), any())).thenAnswer(call ->
                ((Supplier<?>) call.getArgument(2)).get());
        lenient().when(writer.updateInventoryProgress(any(), any(), any(), any())).thenAnswer(call -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            GrHeader update = call.getArgument(1);
            BeanUtils.copyProperties(update, header);
            header.setVersion(header.getVersion() == null ? 1L : header.getVersion() + 1);
            return 1;
        });
        header = GrHeader.builder().id(1L).companyId(137L).code("GR-1").transType("GR-PO")
                .status(1).version(0L).requestStatus("open").build();
    }

    void refreshSetup(List<GrInventoryProgressDTO.Line> snapshot) {
        when(headers.findByCompanyIdAndCode(137L, "GR-1")).thenReturn(Optional.of(header));
        when(transactions.findByCompanyIdAndHeaderId(137L, 1L)).thenAnswer(call -> Stream.of(source(10L, "100")));
        when(inventory.inventoryProgress(context, "GR-1")).thenReturn(snapshot);
        when(logRepo.findByCompanyIdAndCodeAndTypeOrderByStartDateDescIdDesc(eq(137L), eq("GR-1"), eq("GR-PO"), any()))
                .thenReturn(Page.empty());
    }

    @Test
    void draftAndPendingCannotCloseEvenWhenTheyCoverAllQuantity() {
        assertEquals(GrInventoryProgressService.Progress.DRAFT, calculate(line(10L, 5, "100")));
        assertEquals(GrInventoryProgressService.Progress.PENDING, calculate(line(10L, 2, "100")));
    }

    @Test
    void partialAndSplitReceiptsAreSummedBySourceLine() {
        assertEquals(GrInventoryProgressService.Progress.PARTIAL, calculate(line(10L, 1, "30"), line(10L, 2, "70")));
        assertEquals(GrInventoryProgressService.Progress.COMPLETE, calculate(line(10L, 1, "30"), line(10L, 1, "70")));
    }

    @Test
    void totalsMustNotHideAnUnusedLine() {
        assertThrows(BusinessException.class, () -> GrInventoryProgressService.calculate(
                List.of(source(10L, "50"), source(11L, "50")), List.of(line(10L, 1, "100")), Map.of()));
        assertEquals(GrInventoryProgressService.Progress.PARTIAL, GrInventoryProgressService.calculate(
                List.of(source(10L, "50"), source(11L, "50")), List.of(line(10L, 1, "50")), Map.of()));
    }

    @Test
    void invalidSourceNegativeAndMissingUnitMustNotClose() {
        assertThrows(BusinessException.class, () -> calculate(line(99L, 1, "100")));
        assertThrows(BusinessException.class, () -> calculate(line(10L, 1, "-1")));
        assertThrows(BusinessException.class,
                () -> calculate(new GrInventoryProgressDTO.Line(10L, null, 1, BigDecimal.TEN)));
        assertThrows(BusinessException.class,
                () -> GrInventoryProgressService.calculate(List.of(), List.of(), Map.of()));
    }

    @Test
    void normalizedUnitsAndEmptySnapshot() {
        assertEquals(GrInventoryProgressService.Progress.COMPLETE, calculate(
                new GrInventoryProgressDTO.Line(10L, " ea ", 1, new BigDecimal("100"))));
        assertEquals(GrInventoryProgressService.Progress.NONE, calculate());
    }

    @Test
    void completeReceiptClosesOnlyAfterFmConfirmationAndIsIdempotent() {
        refreshSetup(List.of(line(10L, 1, "100")));
        when(fm.getObject()).thenReturn(registry);
        service.refresh(context, "GR-1");
        assertEquals("close", header.getRequestStatus());
        assertEquals("CLOSED", header.getInventoryCloseState());
        assertTrue(header.getInventoryClosed());
        service.refresh(context, "GR-1");
        verify(registry, times(1)).closeDataStrict(context, "GR", "GR-1");
    }

    @Test
    void fmFailureKeepsReceiptAndPoUsageAndAllowsSeparateRetry() {
        refreshSetup(List.of(line(10L, 1, "100")));
        when(fm.getObject()).thenReturn(registry);
        doThrow(new IllegalStateException("FM timeout")).doNothing().when(registry)
                .closeDataStrict(context, "GR", "GR-1");
        service.refresh(context, "GR-1");
        assertEquals("open", header.getRequestStatus());
        assertEquals("COMPLETE", header.getInventoryProgress());
        assertEquals("ERROR", header.getInventoryCloseState());
        assertTrue(header.getInventorySynced());
        verify(logs).saveLog(
                argThat(entry -> "ERROR".equals(entry.getState()) && "FM timeout".equals(entry.getMessageError())));
        service.refresh(context, "GR-1");
        assertEquals("close", header.getRequestStatus());
        verify(transactions, never()).save(any());
    }

    @Test
    void snapshotFailureDoesNotPretendNoBudgetOrNoUsage() {
        refreshSetup(List.of());
        when(inventory.inventoryProgress(context, "GR-1")).thenThrow(
                new IllegalStateException("Inventory unavailable"));
        service.refresh(context, "GR-1");
        assertEquals("ERROR", header.getInventoryCloseState());
        assertEquals("open", header.getRequestStatus());
        verifyNoInteractions(fm);
    }

    @Test
    void partialReceiptUpdatesRequestWithoutCallingFm() {
        refreshSetup(List.of(line(10L, 1, "40"), line(10L, 5, "60")));
        service.refresh(context, "GR-1");
        assertEquals("partial", header.getRequestStatus());
        verifyNoInteractions(fm);
    }

    @Test
    void manualOrApClosureCannotBeReopenedByLateCallback() {
        header.setRequestStatus("close");
        refreshSetup(List.of(line(10L, 1, "40")));
        service.refresh(context, "GR-1");
        assertEquals("close", header.getRequestStatus());
        verifyNoInteractions(fm);
    }

    @Test
    void reversalAfterAutoCloseRequiresReviewRatherThanReopeningClosedBudget() {
        header.setRequestStatus("close");
        header.setInventoryClosed(true);
        refreshSetup(List.of());
        service.refresh(context, "GR-1");
        assertEquals("REVIEW_REQUIRED", header.getInventoryCloseState());
        assertEquals("close", header.getRequestStatus());
        verifyNoInteractions(fm);
    }

    @Test
    void cannotCloseBeforeGrApproval() {
        header.setStatus(2);
        refreshSetup(List.of(line(10L, 1, "100")));
        service.refresh(context, "GR-1");
        assertEquals("WAITING", header.getInventoryCloseState());
        assertEquals("open", header.getRequestStatus());
        verifyNoInteractions(fm);
    }

    @Test
    void manualCloseFmFailureIsReturnedAndLoggedWithoutClosingGr() {
        when(headers.findByCompanyIdAndId(137L, 1L)).thenReturn(Optional.of(header));
        when(headers.findByCompanyIdAndCode(137L, "GR-1")).thenReturn(Optional.of(header));
        when(fm.getObject()).thenReturn(registry);
        doThrow(new IllegalStateException("FM failure")).when(registry).closeDataStrict(context, "GR", "GR-1");
        assertThrows(BusinessException.class, () -> service.closeManually(context, 1L));
        assertEquals("open", header.getRequestStatus());
        verify(writer, never()).updateInventoryProgress(any(), any(), any(), any());
        verify(logs).saveLog(
                argThat(entry -> "GR_MANUAL_CLOSE".equals(entry.getMethod()) && "ERROR".equals(entry.getState())));
    }

    @Test
    void manualCloseRequiresApprovedAndOpenGr() {
        header.setStatus(2);
        when(headers.findByCompanyIdAndId(137L, 1L)).thenReturn(Optional.of(header));
        when(headers.findByCompanyIdAndCode(137L, "GR-1")).thenReturn(Optional.of(header));
        assertThrows(BusinessException.class, () -> service.closeManually(context, 1L));
        verifyNoInteractions(fm);
    }

    @Test
    void wrongTenantOrMissingHeaderFailsBeforeCallingInventory() {
        when(headers.findByCompanyIdAndCode(137L, "GR-1")).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.refresh(context, "GR-1"));
        verifyNoInteractions(inventory, fm);
    }

    @Test
    void convertsReceiptUnitsBeforeComparingEachSourceLine() {
        ItemDTO item = ItemDTO.builder().id(100L).unit("EA").exchanges(List.of(
                ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(BigDecimal.TEN).build())).build();
        assertEquals(GrInventoryProgressService.Progress.COMPLETE, GrInventoryProgressService.calculate(
                List.of(source(10L, "100")), List.of(new GrInventoryProgressDTO.Line(
                        10L, "BOX", 1, BigDecimal.TEN)), Map.of(100L, item)));
    }

    @Test
    void mergedHistoryShowsWarehouseKafkaErrorsWithoutCallbackReachingPo() {
        when(headers.findByCompanyIdAndCode(137L, "GR-1")).thenReturn(Optional.of(header));
        when(logRepo.findByCompanyIdAndCodeAndTypeOrderByStartDateDescIdDesc(eq(137L), eq("GR-1"), eq("GR-PO"), any()))
                .thenReturn(Page.empty());
        when(inventory.inventoryAttempts(context, "GR-1")).thenReturn(List.of(
                new GrInventoryProgressDTO.Attempt(2L, Instant.now(), "GR_WAREHOUSE_PROCESS", "ERROR",
                        "Receipt failed")));
        GrInventoryProgressDTO result = service.get(context, "GR-1");
        assertEquals("Receipt failed", result.attempts().getFirst().message());
        assertNull(result.warehouseLogError());
    }

    @Test
    void warehouseUnavailableStillReturnsLocalFmHistory() {
        when(headers.findByCompanyIdAndCode(137L, "GR-1")).thenReturn(Optional.of(header));
        when(logRepo.findByCompanyIdAndCodeAndTypeOrderByStartDateDescIdDesc(eq(137L), eq("GR-1"), eq("GR-PO"), any()))
                .thenReturn(Page.empty());
        when(inventory.inventoryAttempts(context, "GR-1")).thenThrow(new IllegalStateException("Unavailable"));
        assertEquals("Unavailable", service.get(context, "GR-1").warehouseLogError());
    }

    private GrInventoryProgressService.Progress calculate(GrInventoryProgressDTO.Line... lines) {
        return GrInventoryProgressService.calculate(List.of(source(10L, "100")), List.of(lines), Map.of());
    }

    private static GrTransaction source(Long id, String quantity) {
        return GrTransaction.builder().id(id).itemId(100L).unit("EA").quantity(new BigDecimal(quantity)).status(1)
                .build();
    }

    private static GrInventoryProgressDTO.Line line(Long id, int status, String quantity) {
        return new GrInventoryProgressDTO.Line(id, "EA", status, new BigDecimal(quantity));
    }

    @Test
    void httpCallsRunOutsideDbTransactionsAndNativeCasRunsInsideShortTransaction() {
        refreshSetup(List.of(line(10L, 1, "100")));
        when(fm.getObject()).thenReturn(registry);
        when(inventory.inventoryProgress(context, "GR-1")).thenAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return List.of(line(10L, 1, "100"));
        });
        doAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return null;
        }).when(registry).closeDataStrict(context, "GR", "GR-1");
        service.refresh(context, "GR-1");
        assertEquals("close", header.getRequestStatus());
    }

    @Test
    void receiptCancelledWhileFmClosesMustNotCloseGr() {
        refreshSetup(List.of(line(10L, 1, "100")));
        when(fm.getObject()).thenReturn(registry);
        when(inventory.inventoryProgress(context, "GR-1"))
                .thenReturn(List.of(line(10L, 1, "100")), List.of());
        service.refresh(context, "GR-1");
        assertEquals("open", header.getRequestStatus());
        assertEquals("NONE", header.getInventoryProgress());
        assertEquals("REVIEW_REQUIRED", header.getInventoryCloseState());
    }

    @Test
    void concurrentHeaderEditAfterFmMustNotBeOverwritten() {
        refreshSetup(List.of(line(10L, 1, "100")));
        when(fm.getObject()).thenReturn(registry);
        doAnswer(call -> {
            header.setVersion(1L);
            return 0;
        }).doAnswer(call -> {
            GrHeader update = call.getArgument(1);
            BeanUtils.copyProperties(update, header);
            return 1;
        }).when(writer).updateInventoryProgress(any(), any(), any(), any());
        service.refresh(context, "GR-1");
        assertEquals("open", header.getRequestStatus());
        assertEquals("REVIEW_REQUIRED", header.getInventoryCloseState());
        verify(logs).saveLog(argThat(entry -> "ERROR".equals(entry.getState())));
    }

    @Test
    void metadataHttpAlsoRunsOutsideDbTransaction() {
        refreshSetup(List.of(new GrInventoryProgressDTO.Line(10L, "BOX", 1, BigDecimal.TEN)));
        when(fm.getObject()).thenReturn(registry);
        ItemDTO item = ItemDTO.builder().id(100L).unit("EA").exchanges(List.of(
                ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(BigDecimal.TEN).build())).build();
        when(catalog.itemsWithExchangesByIds(eq(context), anySet())).thenAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return Map.of(100L, item);
        });
        service.refresh(context, "GR-1");
        assertEquals("close", header.getRequestStatus());
    }

    @Test
    void publicIntegrationEntrypointsSuspendCallerTransactions() {
        for (Method method : GrInventoryProgressService.class.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                assertEquals(Propagation.NOT_SUPPORTED, method.getAnnotation(Transactional.class).propagation());
            }
        }
    }

    @Test
    void sourcePoBudgetClosesOutsideDbAndUpdatesOrderOnlyAfterConfirmation() {
        GrTransaction source = source(10L, "100");
        source.setRefHeaderCode("PO-1");
        when(transactions.findByCompanyIdAndHeaderId(137L, 1L)).thenAnswer(call -> Stream.of(source));
        when(headers.findByCompanyIdAndId(137L, 1L)).thenReturn(Optional.of(header));
        when(fm.getObject()).thenReturn(registry);
        GrHeaderService headerService = mock(GrHeaderService.class);
        when(headerService.getCloseHeaderCodesByRefUsage(eq(context), anySet(), any()))
                .thenReturn(Set.of("PO-1"));
        doAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return null;
        }).when(registry).closeDataStrict(context, "PO", "PO-1");
        when(orders.updateOrderStatusClose(eq(137L), anySet(), any())).thenAnswer(call -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            return 1;
        });
        try (MockedStatic<StaticContextAccessor> accessor = mockStatic(StaticContextAccessor.class)) {
            accessor.when(() -> StaticContextAccessor.getBean(GrHeaderService.class)).thenReturn(headerService);
            service.closeSourceOrders(context, 1L);
        }
        verify(orders).updateOrderStatusClose(eq(137L), anySet(), any());
    }

    @Test
    void headerIsDetachedBeforeHttpSoNativeCasCannotLeaveAStaleOivEntity() {
        refreshSetup(List.of(line(10L, 1, "40")));
        when(inventory.inventoryProgress(context, "GR-1")).thenAnswer(call -> {
            verify(entityManager, atLeastOnce()).detach(header);
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            return List.of(line(10L, 1, "40"));
        });
        service.refresh(context, "GR-1");
        assertEquals("partial", header.getRequestStatus());
    }

    @Test
    void manualCloseReturnsCommittedVersionWithoutJpaMerge() {
        when(headers.findByCompanyIdAndId(137L, 1L)).thenReturn(Optional.of(header));
        when(headers.findByCompanyIdAndCode(137L, "GR-1")).thenReturn(Optional.of(header));
        when(fm.getObject()).thenReturn(registry);
        GrHeader result = service.closeManually(context, 1L);
        assertEquals("close", result.getRequestStatus());
        assertEquals(1L, result.getVersion());
        assertEquals("CLOSED", result.getInventoryCloseState());
        verify(headers, never()).save(any());
        verify(registry).closeDataStrict(context, "GR", "GR-1");
    }

    static class TestTransactionManager extends AbstractPlatformTransactionManager {
        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }
}
