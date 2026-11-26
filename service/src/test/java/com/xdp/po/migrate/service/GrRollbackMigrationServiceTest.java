package com.xdp.po.migrate.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.integration.InvRefClient;
import com.xdp.po.migrate.dto.GrRollbackRequest;
import com.xdp.po.migrate.policy.MigrationTenantScope;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.service.GrHeaderService;
import com.xdp.po.service.support.SupportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrRollbackMigrationServiceTest {
    private final RequestContext context = RequestContext.of(137L, "operator");
    private final GrHeaderRepo headers = mock(GrHeaderRepo.class);
    private final GrTransactionRepo transactions = mock(GrTransactionRepo.class);
    private final RefUsageRepo usages = mock(RefUsageRepo.class);
    private final PoHeaderRepo purchaseOrders = mock(PoHeaderRepo.class);
    private final GrHeaderService grService = mock(GrHeaderService.class);
    private final SupportService support = mock(SupportService.class);
    private final InvRefClient inventory = mock(InvRefClient.class);
    private final FmHandlerRegistry finance = mock(FmHandlerRegistry.class);
    private final GrMigrationWorkflowCancellation workflow = mock(GrMigrationWorkflowCancellation.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final NamedParameterJdbcTemplate namedJdbc = mock(NamedParameterJdbcTemplate.class);
    private final MigrationTenantScope tenantScope = mock(MigrationTenantScope.class);
    private final GrRollbackMigrationService service = new GrRollbackMigrationService(headers, transactions,
            usages, purchaseOrders, grService, support, inventory, finance, workflow, jdbc, namedJdbc, tenantScope);
    private GrHeader header;
    private GrTransaction line;
    private RefUsage usage;
    private GrRollbackRequest request;

    @BeforeEach
    void setup() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("vi"));
        header = GrHeader.builder().id(10L).companyId(137L).code("GR-PO-20261126-000001")
                .status(STATUS_APPROVED).transType("GR-PO").transDate(context.getRequestTime())
                .inventorySynced(false).build();
        line = GrTransaction.builder().id(20L).companyId(137L).code("GR-LINE-000001")
                .headerId(10L).headerCode(header.getCode()).refId(30L).refHeaderCode("PO-1")
                .refCode("PO-LINE-1").itemId(40L).quantity(BigDecimal.TEN).status(STATUS_APPROVED).build();
        usage = RefUsage.builder().id(50L).companyId(137L).sourceType("PO").sourceCode("PO-1")
                .sourceTransId(30L).targetType("GR").targetCode(header.getCode()).targetTransId(20L)
                .quantity(BigDecimal.TEN).baseQuantity(BigDecimal.TEN).status(ENTITY_ACTIVE).build();
        request = new GrRollbackRequest();
        request.setCodes(List.of(header.getCode()));
        request.setCheck(false);
        when(headers.findByCompanyIdAndCodeIn(eq(137L), anySet())).thenAnswer(call -> Stream.of(header));
        when(transactions.findByCompanyIdAndHeaderIdIn(137L, Set.of(10L))).thenReturn(List.of(line));
        when(usages.migrationGrUsages(eq(137L), anySet(), anySet())).thenReturn(List.of(usage));
        when(namedJdbc.queryForObject(anyString(), anyMap(), eq(Integer.class))).thenReturn(0);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(grService.generateCode(eq(context), any())).thenReturn("GR-PO-20261126-000002");
        when(support.generateCode(eq(context), eq(EntityType.gr_transaction), anyMap())).thenReturn("GR-LINE-000002");
        when(inventory.findExistingInvCodes(eq(137L), anySet())).thenReturn(Set.of());
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void rotatesBothCodesPreservesReferenceAndResetsBothStatuses() {
        Map<String, Object> result = service.rollback(context, request);
        assertThat(result).containsEntry("applied", true);
        assertThat(result.get("changes")).asList().containsExactly(Map.of("id", 10L,
                "oldCode", "GR-PO-20261126-000001", "newCode", "GR-PO-20261126-000002"));
        assertThat(header.getId()).isEqualTo(10L);
        assertThat(header.getStatus()).isEqualTo(STATUS_NEW);
        assertThat(header.getInventorySynced()).isFalse();
        assertThat(header.getRequestStatus()).isEqualTo(BusinessStatus.OPEN.getValue());
        assertThat(line.getStatus()).isEqualTo(STATUS_NEW);
        assertThat(line.getCode()).isEqualTo("GR-LINE-000002");
        assertThat(line.getHeaderCode()).isEqualTo(header.getCode());
        assertThat(line.getRefId()).isEqualTo(30L);
        assertThat(line.getRefCode()).isEqualTo("PO-LINE-1");
        assertThat(line.getQuantity()).isEqualByComparingTo(BigDecimal.TEN);
        assertThat(usage.getStatus()).isEqualTo(ENTITY_INACTIVE);
        assertThat(usage.getQuantity()).isZero();
        assertThat(usage.getBaseQuantity()).isZero();
        InOrder order = inOrder(finance, workflow, purchaseOrders, usages, transactions, headers);
        order.verify(finance).deleteForMigration(context, "GR", 10L);
        order.verify(workflow).cancel(context, 10L);
        order.verify(purchaseOrders).updatePoHeaderOrderStatusOpenByGrCode(137L, Set.of("GR-PO-20261126-000001"));
        order.verify(usages).saveAll(List.of(usage));
        order.verify(transactions).saveAll(List.of(line));
        order.verify(headers).saveAll(List.of(header));
    }

    @Test
    void workflowFailureIsReturnedAsWarningAndDoesNotStopReset() {
        doThrow(new IllegalStateException("workflow unavailable")).when(workflow)
                .cancel(eq(context), anyLong());
        Map<String, Object> result = service.rollback(context, request);
        assertThat(result.get("workflowCancelWarnings")).isEqualTo(List.of("GR-PO-20261126-000001"));
        verify(headers).saveAll(List.of(header));
        assertThat(header.getCode()).endsWith("000002");
    }

    @Test
    void financeFailureStopsBeforeWorkflowOrLocalMutation() {
        doThrow(new IllegalStateException("FM unavailable")).when(finance).deleteForMigration(context, "GR", 10L);
        assertThatThrownBy(() -> service.rollback(context, request)).hasMessageContaining("FM unavailable");
        verifyNoInteractions(workflow);
        verify(headers, never()).saveAll(any());
        assertThat(header.getCode()).endsWith("000001");
        assertThat(line.getStatus()).isEqualTo(STATUS_APPROVED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"INVOICE_AP", "INV-GR", "GR"})
    void outgoingReferencesBlockEvenZeroQuantity(String targetType) {
        usage.setSourceType("GR");
        usage.setTargetType(targetType);
        usage.setSourceCode(header.getCode());
        usage.setQuantity(BigDecimal.ZERO);
        assertBlocked("tham chiếu");
    }

    @Test
    void inconsistentIncomingReferenceBlocksRatherThanReleasesAnotherDocument() {
        usage.setTargetTransId(999L);
        assertBlocked("tham chiếu");
    }

    @Test
    void warehouseReceiptBlocksEvenWhenInventorySyncedFlagIsFalse() {
        when(inventory.findExistingInvCodes(137L, Set.of(header.getCode()))).thenReturn(Set.of(header.getCode()));
        assertBlocked("đã tồn tại ở Kho");
    }

    @Test
    void warehouseLookupFailureNeverCountsAsAnEmptyWarehouse() {
        when(inventory.findExistingInvCodes(anyLong(), anySet())).thenThrow(new IllegalStateException("Kho timeout"));
        assertBlocked("Kho timeout");
    }

    @Test
    void draftReturnLineBlocks() {
        when(namedJdbc.queryForObject(anyString(), anyMap(), eq(Integer.class))).thenReturn(1);
        assertBlocked("phụ thuộc");
    }

    @Test
    void checkOnlyConsumesNoCodesAndCallsNoWorkflowOrFinance() {
        request.setCheck(true);
        assertThat(service.rollback(context, request)).containsEntry("applied", false);
        verifyNoInteractions(grService, support, finance, workflow);
        verify(headers, never()).saveAll(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2, 5, -1})
    void nonApprovedStateBlocks(int status) {
        header.setStatus(status);
        assertBlocked("đã phê duyệt");
    }

    @Test
    void headerGeneratorSkipsOldCodeAndWarehouseCollision() {
        when(grService.generateCode(eq(context), any())).thenReturn(header.getCode(), "TAKEN", "NEW");
        when(inventory.findExistingInvCodes(137L, Set.of("TAKEN"))).thenReturn(Set.of("TAKEN"));
        service.rollback(context, request);
        assertThat(header.getCode()).isEqualTo("NEW");
        verify(grService, times(3)).generateCode(eq(context), any());
    }

    @Test
    void duplicateLineCodeConsumesNextCodeFromSource() {
        when(support.generateCode(eq(context), eq(EntityType.gr_transaction), anyMap()))
                .thenReturn("GR-PO-20261126-000002", "GR-LINE-000002");
        service.rollback(context, request);
        assertThat(line.getCode()).isEqualTo("GR-LINE-000002");
        verify(support, times(2)).generateCode(eq(context), eq(EntityType.gr_transaction), anyMap());
    }

    @Test
    void stuckGeneratorFailsBeforeExternalSideEffects() {
        when(grService.generateCode(eq(context), any())).thenReturn(header.getCode());
        assertBlocked("Nguồn sinh mã");
    }

    @Test
    void missingHeaderBlocks() {
        when(headers.findByCompanyIdAndCodeIn(eq(137L), anySet())).thenAnswer(call -> Stream.empty());
        assertBlocked("Thiếu GR");
    }

    @Test
    void inactiveLinesAreRenamedWithoutBeingResurrected() {
        line.setStatus(ENTITY_INACTIVE);
        when(usages.migrationGrUsages(eq(137L), anySet(), anySet())).thenReturn(List.of());
        service.rollback(context, request);
        assertThat(line.getCode()).isEqualTo("GR-LINE-000002");
        assertThat(line.getStatus()).isEqualTo(ENTITY_INACTIVE);
    }

    @Test
    void legacyMissingHeaderCodeUsesHeaderIdAndWritesTheNewHeaderCode() {
        line.setHeaderCode(null);
        service.rollback(context, request);
        assertThat(line.getHeaderCode()).isEqualTo(header.getCode());
    }

    @Test
    void existingPoCodeIsSkippedWhenMdReturnsIt() {
        when(grService.generateCode(eq(context), any())).thenReturn("EXISTING", "NEW");
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(1, 0, 0);
        service.rollback(context, request);
        assertThat(header.getCode()).isEqualTo("NEW");
    }

    @Test
    void grWithNoLinesStillChecksReferencesByCodeWithoutEmptyInParameters() {
        request.setCheck(true);
        when(transactions.findByCompanyIdAndHeaderIdIn(137L, Set.of(10L))).thenReturn(List.of());
        when(usages.migrationGrUsages(137L, Set.of(header.getCode()), Set.of(-1L))).thenReturn(List.of());
        assertThat(service.rollback(context, request)).containsEntry("applied", false);
        verify(usages).migrationGrUsages(137L, Set.of(header.getCode()), Set.of(-1L));
        verifyNoInteractions(finance, workflow, grService, support);
    }

    @Test
    void nullOrEmptyRequestCodesFailBeforeTenantOrRepositories() {
        request.setCodes(null);
        assertThatThrownBy(() -> service.rollback(context, request)).isInstanceOf(RuntimeException.class);
        request.setCodes(List.of());
        assertThatThrownBy(() -> service.rollback(context, request)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> service.rollback(null, request)).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(tenantScope, jdbc, headers, transactions, usages, inventory, finance, workflow);
    }

    private void assertBlocked(String message) {
        assertThatThrownBy(() -> service.rollback(context, request)).hasMessageContaining(message);
        verifyNoInteractions(finance, workflow);
        verify(headers, never()).saveAll(any());
        verify(transactions, never()).saveAll(any());
        verify(usages, never()).saveAll(any());
    }
}
