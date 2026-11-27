package com.xdp.po.service;

import com.xdp.po.integration.PurchasingIdentityResolver;

import com.xdp.po.integration.InvRefClient;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.TransactionTypeDTO;
import com.xdp.md.sdk.shared.TransactionTypeSharedService;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.response.GrResponse;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.integration.InventoryProcess;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.*;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.workflow.sdk.service.WorkflowService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrHeaderSyncModeServiceTest {

    private final RequestContext context = RequestContext.of(137L, "test");

    private final GrHeaderRepo headers = mock(GrHeaderRepo.class);

    private final GrTransactionRepo transactions = mock(GrTransactionRepo.class);

    private final GrInvSyncConfigService configs = mock(GrInvSyncConfigService.class);

    private final GrReceiptExpiryService expiry = mock(GrReceiptExpiryService.class);

    private final GrStockLimitService stockLimits = mock(GrStockLimitService.class);

    private final TransactionTypeSharedService types = mock(TransactionTypeSharedService.class);

    private final InventoryProcess inventory = mock(InventoryProcess.class);

    private final GrTransactionService lines = mock(GrTransactionService.class);

    private final GrHeaderService service = spy(new GrHeaderService(
            mock(PoHeaderRepo.class), mock(PurchasingIdentityResolver.class), headers, transactions, mock(PoTransactionRepo.class),
            mock(RefUsageRepo.class), mock(RefUsagePoService.class), mock(LogSyncDataService.class),
            mock(SupportService.class), mock(WorkflowService.class), types, inventory, configs, expiry, stockLimits,
            mock(EntityReferenceResolver.class), mock(SharedItemWarehouseAPI.class), mock(MdPoCatalog.class), mock(InvRefClient.class),
            mock(ExecuteCrmMdService.class)));

    @BeforeEach
    void setup() {
        TransactionTypeDTO type = new TransactionTypeDTO();
        type.setType("GR-PO");
        when(types.getByCode(137L, "test", "GR-PO")).thenReturn(type);
        when(headers.save(any())).thenAnswer(call -> call.getArgument(0));
        doReturn("GR-001").when(service).generateCode(eq(context), any());
        doReturn(lines).when(service).getGrTransactionService();
    }

    @Test
    void createWithLineErrorsReturnsDiagnosticsWithoutReloadingAnUnsavedHeader() {
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
        TransactionProcessor processor = mock(TransactionProcessor.class);
        doReturn(processor).when(service).getTransactionProcessor();
        GrRequest request = GrRequest.builder().header(payload())
                .item(TransactionRequest.<GrTransactionDTO>builder().transactions(List.of()).showError(true).build())
                .build();
        Map<Long, List<InfoMessageDTO>> errors = Map.of(-158964L, List.of(InfoMessageDTO.builder()
                .field("expiredAt").message("Vui lòng kiểm tra lại ngày sản xuất của vật tư.").build()));
        when(processor.process(eq(context), eq("GR-PO"), same(request.getHeader()), same(request.getItem())))
                .thenReturn(errors);

        GrResponse response = service.createV2(context, request);

        assertThat(response.getItem().isError()).isTrue();
        assertThat(response.getItem().getInfoMessages()).isEqualTo(errors);
        assertThat(response.getHeader()).isNull();
        verify(service, never()).getById(any(), any());
        verifyNoInteractions(headers);
    }

    @Test
    void successfulCreateReloadsThePersistedHeader() {
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
        TransactionProcessor processor = mock(TransactionProcessor.class);
        doReturn(processor).when(service).getTransactionProcessor();
        GrRequest request = GrRequest.builder().header(payload())
                .item(TransactionRequest.<GrTransactionDTO>builder().transactions(List.of()).build()).build();
        GrHeaderDTO persisted = GrHeaderDTO.builder().id(10L).code("GR-001").build();
        when(processor.process(eq(context), eq("GR-PO"), same(request.getHeader()), same(request.getItem())))
                .thenReturn(Map.of());
        doReturn(persisted).when(service).getById(eq(context), anyLong());

        GrResponse response = service.createV2(context, request);

        assertThat(response.getItem().isError()).isFalse();
        assertThat(response.getHeader()).isSameAs(persisted);
        verify(service).getById(context, request.getHeader().getId());
    }

    @Test
    void taoJpaChotCauHinhManualBatChapPayloadTrueVaNgayGRKhacThoiDiemTao() {
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(false, context.getRequestTime(), 10L));
        GrHeaderDTO payload = payload();
        payload.setSyncAuto(true);
        payload.setTransDate(context.getRequestTime().minusSeconds(86400));
        GrHeader created = service.create(context, payload);
        assertThat(created.getSyncAuto()).isFalse();
        assertThat(created.getCompanyId()).isEqualTo(137L);
        assertThat(created.getInventorySynced()).isFalse();
        verify(configs).effective(context, null);
    }

    @Test
    void taoJpaCauHinhAutoKhongTinPayloadManual() {
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
        GrHeaderDTO payload = payload();
        payload.setSyncAuto(false);
        assertThat(service.create(context, payload).getSyncAuto()).isTrue();
    }

    @Test
    void syncLaiGiuModeTrongGRKhongTraCauHinhMoi() {
        GrHeaderDTO stored = GrHeaderDTO.builder().id(10L).code("GR-001").transType("GR-PO")
                .syncAuto(false).inventorySynced(true).build();
        doReturn(stored).when(service).getById(context, 10L);
        when(transactions.getGrTransactionDTOsBy(eq(137L), eq(10L), anySet(), anySet(), eq(-1)))
                .thenAnswer(call -> Stream.empty());
        service.syncInventory(context, 10L);
        assertThat(stored.getSyncAuto()).isFalse();
        assertThat(stored.getInventorySynced()).isFalse();
        verify(headers).updateInventorySynced(137L, "GR-001", false);
        verify(inventory).syncInventory(eq(context), same(stored), anyList());
        verifyNoInteractions(configs);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void suaJpaGanLaiCauHinhHienTaiKhongTinPayloadVaKhongDoiInventorySynced(boolean mode) {
        GrHeader existing = editable(!mode);
        existing.setTransCode("GR-PO");
        existing.setInventorySynced(true);
        when(headers.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(existing));
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(mode, context.getRequestTime(), 100L));
        GrHeaderDTO payload = payload();
        payload.setCode(existing.getCode());
        payload.setSyncAuto(!mode);
        assertThat(service.update(context, 10L, payload).getSyncAuto()).isEqualTo(mode);
        assertThat(existing.getInventorySynced()).isTrue();
        verify(configs).effective(context, null);
        verify(headers).save(existing);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void guiDuyetChotLaiCheDoTruocFMVaWorkflow(boolean workflow) {
        GrHeader existing = editable(true);
        when(headers.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(existing));
        when(transactions.findByCompanyIdAndHeaderId(137L, 10L)).thenAnswer(ignored ->
                Stream.of(GrTransaction.builder().id(101L).headerId(10L).build()));
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(false, context.getRequestTime(), 100L));
        FmHandlerRegistry fm = mock(FmHandlerRegistry.class);
        doReturn(fm).when(service).getFmHandlerRegistry();
        doReturn(Map.of()).when(service).handleRefUsage(any(), anyString(), anyString(), anyLong(), any(), eq(false));
        when(fm.createData(context, "GR", 10L, 2)).thenAnswer(ignored -> {
            assertThat(existing.getSyncAuto()).isFalse();
            return FMResponse.builder().checkFM(true).build();
        });
        StockLimitResult warning = new StockLimitResult("WARN", false, List.of());
        doAnswer(ignored -> { existing.setStockLimit(warning); return null; })
                .when(expiry).validateEntities(eq(context), same(existing), anyList(), eq(true));
        FMResponse result = workflow ? service.startRequest(context, 10L)
                : service.sendRequestWithoutWorkflow(context, 10L);
        assertThat(result.getStockLimit()).isSameAs(warning);
        assertThat(existing.getStatus()).isEqualTo(2);
        assertThat(existing.getSyncAuto()).isFalse();
        verify(configs).effective(context, null);
        verify(headers).saveAndFlush(existing);
        InOrder order = inOrder(configs, stockLimits, expiry, fm, headers);
        order.verify(configs).effective(context, null);
        order.verify(expiry).validateEntities(eq(context), same(existing), anyList(), eq(true));
        order.verify(fm).createData(context, "GR", 10L, 2);
        order.verify(headers).saveAndFlush(existing);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void maximumBlocksBothSubmissionPathsBeforeWorkflowAndRefUsage(boolean workflow) {
        GrHeader existing = editable(true);
        when(headers.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(existing));
        when(transactions.findByCompanyIdAndHeaderId(137L, 10L)).thenAnswer(ignored ->
                Stream.of(GrTransaction.builder().id(101L).headerId(10L).build()));
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
        doThrow(new BusinessException("Reached Max")).when(expiry)
                .validateEntities(eq(context), same(existing), anyList(), eq(true));
        assertThatThrownBy(() -> {
            if (workflow) service.startRequest(context, 10L);
            else service.sendRequestWithoutWorkflow(context, 10L);
        }).isInstanceOf(BusinessException.class).hasMessageContaining("Max");
        verify(service, never()).handleRefUsage(any(), anyString(), anyString(), anyLong(), any(), anyBoolean());
        verify(expiry).validateEntities(eq(context), same(existing), anyList(), eq(true));
        verify(headers, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void invalidExpiryBlocksBothSubmissionPathsBeforeRemoteSideEffects(boolean workflow) {
        GrHeader existing = editable(true);
        when(headers.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(existing));
        when(transactions.findByCompanyIdAndHeaderId(137L, 10L)).thenAnswer(ignored ->
                Stream.of(GrTransaction.builder().id(101L).headerId(10L).build()));
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(true, context.getRequestTime(), null));
        doThrow(new BusinessException("invalid expiry")).when(expiry)
                .validateEntities(eq(context), same(existing), anyList(), eq(true));
        FmHandlerRegistry fm = mock(FmHandlerRegistry.class);
        doReturn(fm).when(service).getFmHandlerRegistry();
        assertThatThrownBy(() -> {
            if (workflow) {
                service.startRequest(context, 10L);
            } else {
                service.sendRequestWithoutWorkflow(context, 10L);
            }
        }).isInstanceOf(BusinessException.class);
        assertThat(existing.getStatus()).isEqualTo(5);
        verifyNoInteractions(fm, inventory);
        verify(headers, never()).saveAndFlush(any());
        verify(service, never()).handleRefUsage(any(), anyString(), anyString(), anyLong(), any(), anyBoolean());
    }

    @Test
    void phieuDaGuiHoacDaDuyetKhongBiSuaModeQuaUpdate() {
        GrHeader existing = editable(false);
        existing.setStatus(1);
        when(headers.findByCompanyIdAndId(137L, 10L)).thenReturn(Optional.of(existing));
        GrHeaderDTO payload = payload();
        payload.setCode(existing.getCode());
        assertThatThrownBy(() -> service.update(context, 10L, payload)).isInstanceOf(BusinessException.class);
        assertThat(existing.getSyncAuto()).isFalse();
        verifyNoInteractions(configs);
        verify(headers, never()).save(any());
    }

    private GrHeader editable(boolean auto) {
        return GrHeader.builder().id(10L).companyId(137L).code("GR-001").name("GR 001").transType("GR-PO")
                .transDate(context.getRequestTime()).status(5).syncAuto(auto).totalAmount(BigDecimal.TEN).build();
    }

    private GrHeaderDTO payload() {
        return GrHeaderDTO.builder().transCode("GR-PO").type("IN").period("202610")
                .currency("VND").exchangeRate(BigDecimal.ONE).transDate(context.getRequestTime())
                .documentDate(context.getRequestTime()).build();
    }
}
