package com.xdp.po.handler.import_data.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.MessageContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.integration.MdItemExchangeService;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.integration.StockLimitClient;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.repository.custom.StockLimitHistoryCustomRepo;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.service.GrStockLimitService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.IdCollector;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.erp.CheckPeriodDTO;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GrImportStockLimitTest {
    @ParameterizedTest
    @CsvSource({"true,BLOCK,false,false", "true,WARN,true,false", "false,BLOCK,true,false",
            "true,BLOCK,false,true", "true,WARN,true,true", "false,BLOCK,true,true"})
    void importChecksWholeFileAndReturnsRowErrorsOrWarnings(boolean auto, String mode, boolean allowed, boolean autoCode) throws Exception {
        RequestContext context = RequestContext.of(137L, "import-test");
        GrInvSyncConfigService configs = mock(GrInvSyncConfigService.class);
        when(configs.effective(context, null)).thenReturn(new GrInvSyncModeDTO(auto, context.getRequestTime(), null));
        MdPoCatalog catalog = mock(MdPoCatalog.class);
        StockLimitClient client = mock(StockLimitClient.class);
        StockLimitHistoryCustomRepo history = mock(StockLimitHistoryCustomRepo.class);
        GrHeaderRepo headersRepo = mock(GrHeaderRepo.class);
        GrHeaderCustomRepo headerSql = mock(GrHeaderCustomRepo.class);
        GrTransactionCustomRepo lineSql = mock(GrTransactionCustomRepo.class);
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        GrStockLimitService limits = new GrStockLimitService(client, configs, headersRepo,
                mock(GrTransactionRepo.class), mock(EntityReferenceResolver.class), catalog,
                history, new MdItemExchangeService(catalog));
        when(client.snapshot(eq(context), any())).thenReturn(new StockLimitResult.Snapshot(mode,
                List.of(BaseTransactionDTO.builder().itemCode("A").unit("EA").quantity(new BigDecimal("50")).build())));
        RefTransactionResponse<GrTransactionDTO> refs = new RefTransactionResponse<>();
        refs.getItemDTOMap().put("A", ItemDTO.builder().id(1L).code("A").unit("EA").status(1)
                .expiryManaged(false).maxOnHand(100).exchanges(List.of()).build());
        refs.getWarehouseDTOMap().put("W1", WarehouseDTO.builder().id(10L).code("W1").build());
        refs.getWarehouseDTOMap().put("W2", WarehouseDTO.builder().id(20L).code("W2").build());
        CheckPeriodDTO period = mock(CheckPeriodDTO.class);
        when(period.isOpen()).thenReturn(true);
        Instant date = context.getRequestTime();
        refs.getCheckPeriodDTOMap().put(DateUtils.formatDate(date, DateUtils.PATTERN_DATE_FORMAT_DMY), period);
        GrImportHandler handler = new PreloadedImport(configs, dataSource, limits, refs);
        ReflectionTestUtils.setField(handler, "grHeaderRepo", headersRepo);
        ReflectionTestUtils.setField(handler, "grHeaderCustomRepo", headerSql);
        ReflectionTestUtils.setField(handler, "grTransactionCustomRepo", lineSql);
        List<GrHeaderDTO> headers = List.of(header(-10L, autoCode ? null : "GR-1", -1L, "W1", date),
                header(-20L, autoCode ? null : "GR-2", -2L, "W2", date));
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), nullable(Object[].class))).thenAnswer(call -> {
                String key = call.getArgument(0);
                Object[] args = call.getArgument(1);
                return "stock_limit.maximum".equals(key)
                        ? "Item=" + args[0] + "; after=" + args[3] + "; max=" + args[4] : key;
            });
            ImportResult result = handler.importData(context, headers, autoCode);
            assertThat(result.isSuccess()).isEqualTo(allowed);
            if (!allowed) {
                assertThat(result.getErrors().getTransactions()).containsOnlyKeys(-2L);
                assertThat(result.getErrors().getTransactions().get(-2L)).singleElement().satisfies(error -> {
                    assertThat(error.getField()).isEqualTo("quantity");
                    assertThat(error.getMessage()).contains("A", "110", "100");
                });
                verifyNoInteractions(lineSql, headerSql, headersRepo, history);
            } else {
                assertThat(headers).allSatisfy(header -> {
                    assertThat(header.getCode()).isNotBlank();
                    assertThat(header.getTransactions()).allSatisfy(line -> {
                        assertThat(line.getHeaderCode()).isEqualTo(header.getCode());
                        assertThat(line.getCode()).isEqualTo(header.getCode() + "_GRT_" + line.getId());
                    });
                });
                verify(lineSql).processSaveAll(eq(connection), eq(context), any());
                verify(headerSql).processSaveAll(eq(connection), eq(context), eq(headers));
                if (auto) {
                    assertThat(result.getStockLimit().blocked()).isFalse();
                    assertThat(result.getStockLimit().violations()).singleElement().satisfies(warning -> {
                        assertThat(warning.quantity()).isEqualByComparingTo("60");
                        assertThat(warning.afterQuantity()).isEqualByComparingTo("110");
                    });
                    verify(history).append(eq(context), argThat(ids -> ids.size() == 2 && ids.containsAll(headers.stream().map(GrHeaderDTO::getId).toList())),
                            isNull(), eq(StockLimitHistoryCustomRepo.IMPORT), eq(result.getStockLimit()));
                } else {
                    assertThat(result.getStockLimit()).isNull();
                    verifyNoInteractions(history);
                }
            }
        }
        if (auto) verify(client).snapshot(eq(context), any());
        else verifyNoInteractions(client);
        verifyNoInteractions(catalog);
    }

    private static GrHeaderDTO header(Long id, String code, Long rowId, String warehouse, Instant date) {
        return GrHeaderDTO.builder().id(id).checkId(id).code(code).syncAuto(false).type("IN").transCode("INV-01")
                .transType("GR-PO").documentDate(date).currency("VND").exchangeRate(BigDecimal.ONE)
                .transactions(List.of(GrTransactionDTO.builder().id(rowId).itemId(1L).itemCode("A")
                        .siteCode("S").warehouseCode(warehouse).unit("EA").quantity(new BigDecimal("30"))
                        .unitCost(BigDecimal.ONE).build())).build();
    }

    /** Biên MD/period đã nạp; còn lại chạy pipeline import và writer GR thật trên mock JDBC. */
    private static class PreloadedImport extends GrImportHandler {
        private final RefTransactionResponse<GrTransactionDTO> refs;

        PreloadedImport(GrInvSyncConfigService configs, DataSource source, GrStockLimitService limits,
                        RefTransactionResponse<GrTransactionDTO> refs) {
            super(configs, source, mock(TenantManager.class), limits);
            this.refs = refs;
        }

        @Override
        protected Map<Integer, String> generateCodeByMap(RequestContext context, Integer count) {
            return Map.of(1, "GR-AUTO-1", 2, "GR-AUTO-2");
        }

        @Override
        public RefTransactionResponse<GrTransactionDTO> initData(RequestContext context, List<GrHeaderDTO> headers) {
            enrichReferences(context, headers, new IdCollector(), refs);
            return refs;
        }
    }
}
