package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.dto.response.StockLimitInfoResponse;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrInvSyncModeDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.integration.StockLimitClient;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.integration.MdItemExchangeService;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.lib.utils.MessageContext;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import java.math.BigDecimal;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Map;
import org.mockito.MockedStatic;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

class GrStockLimitServiceTest {
    private final RequestContext context = RequestContext.of(137L, "tester");
    private final StockLimitClient client = mock(StockLimitClient.class);
    private final GrInvSyncConfigService config = mock(GrInvSyncConfigService.class);
    private final EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);

    private final MdItemExchangeService exchanges = new MdItemExchangeService(mock(MdPoCatalog.class));
    private final GrStockLimitService service = new GrStockLimitService(client, config,
            mock(GrHeaderRepo.class), mock(GrTransactionRepo.class), resolver, mock(MdPoCatalog.class), exchanges);
    private final List<GrTransactionDTO> lines = List.of(GrTransactionDTO.builder().itemCode("A").build());

    @Test
    void manualDoesNotCallInventory() {
        assertThat(service.check(context, header(false), lines, true)).isNull();
        verifyNoInteractions(client);
    }

    @Test
    void autoWarningAllowsSaveAndKeepsWarningInResponse() {
        GrHeaderDTO header = header(true);
        StockLimitResult result = result(false);
        when(client.maximum(context, lines)).thenReturn(result);
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class))).thenReturn("Reached Max");
            assertThat(service.check(context, header, lines, true).violations()).isEqualTo(result.violations());
            assertThat(header.getStockLimit().violations()).isEqualTo(result.violations());
        }
    }

    @Test
    void autoBlockStopsSaveWithoutPreview() {
        when(client.maximum(context, lines)).thenReturn(result(true));
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class))).thenReturn("Reached Max");
            assertThatThrownBy(() -> service.check(context, header(true), lines, true))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Max");
        }
    }

    @Test
    void previewReturnsBlockForUiInsteadOfThrowing() {
        when(client.maximum(context, lines)).thenReturn(result(true));
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class))).thenReturn("Reached Max");
            assertThat(service.check(context, header(true), lines, false).blocked()).isTrue();
        }
    }

    @Test
    void previewUsesCurrentManualConfigInsteadOfClientAutoFlag() {
        when(config.effective(context, null)).thenReturn(new GrInvSyncModeDTO(false, Instant.now(), 1L));
        GrRequest request = GrRequest.builder().header(header(true))
                .item(TransactionRequest.<GrTransactionDTO>builder().transactions(lines).build()).build();
        assertThat(service.preview(context, request).blocked()).isFalse();
        verifyNoInteractions(client, resolver);
    }

    @Test
    void returnToVendorIsOutsideMaximumCheck() {
        GrHeaderDTO header = header(true); header.setTransType("GI-RET");
        assertThat(service.check(context, header, lines, true)).isNull();
        verifyNoInteractions(client);
    }

    @Test
    void inventoryFailureCannotBecomeSuccessfulValidation() {
        when(client.maximum(context, lines)).thenThrow(new BusinessException("Inventory unavailable"));
        assertThatThrownBy(() -> service.check(context, header(true), lines, true))
                .isInstanceOf(BusinessException.class).hasMessageContaining("unavailable");
    }

    @Test
    void lineSaveWarningKeepsExistingErrorContract() {
        InfoResponse response = new StockLimitInfoResponse(result(false));
        assertThat(new ObjectMapper().valueToTree(response).path("stockLimit").path("violations").size()).isEqualTo(1);
        assertThat(response.isError()).isFalse();
        assertThat(response.getInfoMessages()).isEmpty();
    }

    @Test
    void warnLoadsReceiptUnitConversionBeforeRowCheckWithoutReloadingItem() {
        MdPoCatalog md = mock(MdPoCatalog.class);
        GrStockLimitService limits = new GrStockLimitService(client, config,
                mock(GrHeaderRepo.class), mock(GrTransactionRepo.class), resolver, md, exchanges);
        ItemDTO item = ItemDTO.builder().id(1L).code("A").unit("EA").maxOnHand(100).build();
        GrTransactionDTO receipt = GrTransactionDTO.builder().itemId(1L).itemCode("A")
                .siteCode("S").warehouseCode("W").unit("BOX").quantity(BigDecimal.ONE).build();
        BaseTransactionDTO stock = BaseTransactionDTO.builder().itemCode("A").siteCode("S")
                .warehouseCode("W").unit("EA").quantity(new BigDecimal("100")).build();
        when(client.snapshot(eq(context), any())).thenReturn(new StockLimitResult.Snapshot("WARN", List.of(stock)));
        doAnswer(call -> {
            item.setExchanges(List.of(ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA")
                    .rate(BigDecimal.TEN).build()));
            return null;
        }).when(md).loadExchanges(eq(context), any());
        GrHeaderDTO header = header(true);
        GrStockLimitService.Check check = limits.prepare(context, header, List.of(receipt), Map.of(1L, item));
        limits.completeExchanges(context, check, List.of(item));
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class)))
                    .thenReturn("Reached Max");
            check.maximum(receipt, item);
        }
        assertThat(header.getStockLimit().blocked()).isFalse();
        assertThat(header.getStockLimit().violations()).singleElement().satisfies(violation -> {
            assertThat(violation.quantity()).isEqualByComparingTo("10");
            assertThat(violation.afterQuantity()).isEqualByComparingTo("110");
        });
        verify(md).loadExchanges(eq(context), any());
        verify(client).snapshot(eq(context), any());
        verifyNoInteractions(resolver);
    }

    @ParameterizedTest
    @CsvSource({"WARN,100,false", "BLOCK,100,false", "WARN,99,true", "BLOCK,99,true"})
    void maximumAggregatesAcrossWarehousesAndAllowsEquality(String mode, int maximum, boolean violation) {
        ItemDTO item = ItemDTO.builder().id(1L).code("A").unit("EA").maxOnHand(maximum).build();
        BaseTransactionDTO stockA = BaseTransactionDTO.builder().itemCode("A").warehouseCode("A")
                .unit("EA").quantity(new BigDecimal("20")).build();
        BaseTransactionDTO stockOther = BaseTransactionDTO.builder().itemCode("A").warehouseCode("OTHER")
                .unit("EA").quantity(new BigDecimal("30")).build();
        GrStockLimitService.Check check = new GrStockLimitService.Check(
                new StockLimitResult.Snapshot(mode, List.of(stockA, stockOther)), context, exchanges);
        GrTransactionDTO first = GrTransactionDTO.builder().id(1L).itemCode("A").warehouseCode("A")
                .unit("EA").quantity(new BigDecimal("20")).build();
        GrTransactionDTO second = GrTransactionDTO.builder().id(2L).itemCode("A").warehouseCode("X")
                .unit("EA").quantity(new BigDecimal("30")).build();
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class))).thenReturn("Max");
            check.maximum(first, item);
            check.maximum(first, item); // Business và persist cùng ID chỉ cộng một lần.
            if (violation && "BLOCK".equals(mode)) {
                assertThatThrownBy(() -> check.maximum(second, item)).isInstanceOf(BusinessException.class);
            } else {
                check.maximum(second, item);
                assertThat(check.result().violations().isEmpty()).isEqualTo(!violation);
                if (violation) assertThat(check.result().violations()).singleElement().satisfies(v -> {
                    assertThat(v.onHand()).isEqualByComparingTo("50");
                    assertThat(v.quantity()).isEqualByComparingTo("50");
                    assertThat(v.afterQuantity()).isEqualByComparingTo("100");
                });
            }
        }
    }

    @Test
    void savingOneLineCountsUnchangedLinesAndReplacesStoredQuantity() {
        GrTransactionRepo transactions = mock(GrTransactionRepo.class);
        GrStockLimitService limits = new GrStockLimitService(client, config,
                mock(GrHeaderRepo.class), transactions, resolver, mock(MdPoCatalog.class), exchanges);
        ItemDTO item = ItemDTO.builder().id(1L).code("A").unit("EA").maxOnHand(100).build();
        GrTransactionDTO unchanged = GrTransactionDTO.builder().id(2L).itemId(1L).itemCode("A")
                .siteCode("S").warehouseCode("X").unit("EA").quantity(new BigDecimal("30")).build();
        GrTransactionDTO stored = GrTransactionDTO.builder().id(3L).itemId(1L).itemCode("A")
                .siteCode("S").warehouseCode("W").unit("EA").quantity(new BigDecimal("50")).build();
        GrTransactionDTO changed = GrTransactionDTO.builder().id(3L).itemId(1L).itemCode("A")
                .siteCode("S").warehouseCode("W").unit("EA").quantity(new BigDecimal("20")).build();
        when(transactions.findByHeaderIds(eq(137L), any())).thenAnswer(call -> List.of(unchanged, stored).stream());
        when(client.snapshot(eq(context), any())).thenReturn(new StockLimitResult.Snapshot("WARN",
                List.of(BaseTransactionDTO.builder().itemCode("A").unit("EA").quantity(new BigDecimal("60")).build())));
        GrHeaderDTO header = header(true); header.setId(10L);
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(anyString(), any(Object[].class))).thenReturn("Max");
            limits.checkLine(context, header, changed, stored, item);
        }
        assertThat(header.getStockLimit().violations()).singleElement().satisfies(v -> {
            assertThat(v.quantity()).isEqualByComparingTo("50");
            assertThat(v.afterQuantity()).isEqualByComparingTo("110");
        });
    }

    @Test
    void validationResponseHasNoLocalHistorySnapshot() {
        StockLimitResult result = new StockLimitResult("WARN", false, List.of());
        assertThat(new ObjectMapper().valueToTree(result).has("observations")).isFalse();
        assertThat(new ObjectMapper().valueToTree(result).has("checkedAt")).isFalse();
    }

    @Test
    void nextSaveReadsNewInventoryStockForMaximum() {
        ItemDTO item = ItemDTO.builder().id(1L).code("A").unit("EA").maxOnHand(100).build();
        GrHeaderDTO header = header(true);
        List<GrTransactionDTO> rows = List.of(GrTransactionDTO.builder().id(1L).itemCode("A")
                .siteCode("S").warehouseCode("W").unit("EA").quantity(new BigDecimal("30")).build());
        when(client.snapshot(eq(context), any())).thenReturn(
                new StockLimitResult.Snapshot("WARN", List.of(BaseTransactionDTO.builder().itemCode("A")
                        .unit("EA").quantity(new BigDecimal("50")).build())),
                new StockLimitResult.Snapshot("WARN", List.of(BaseTransactionDTO.builder().itemCode("A")
                        .unit("EA").quantity(new BigDecimal("80")).build())));
        GrStockLimitService.Check first = service.prepare(context, header, rows);
        first.maximum(rows.getFirst(), item);
        assertThat(first.result().violations()).isEmpty();
        GrStockLimitService.Check next = service.prepare(context, header, rows);
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            next.maximum(rows.getFirst(), item);
        }
        assertThat(next.result().violations()).singleElement().satisfies(v -> {
            assertThat(v.onHand()).isEqualByComparingTo("80");
            assertThat(v.afterQuantity()).isEqualByComparingTo("110");
        });
        verify(client, times(2)).snapshot(eq(context), any());
    }

    private GrHeaderDTO header(boolean auto) {
        return GrHeaderDTO.builder().transType("GR-PO").syncAuto(auto).build();
    }

    @ParameterizedTest
    @CsvSource({"350.0000000,1.0000000,350,351", "350.1200000,0.0034567,350.12,350.123",
            "350.9996000,0.0009000,351,351.001", "350.0000000,0.0004000,350,350"})
    void localAndInventoryMessagesRoundOnlyDisplay(String stock, String receipt,
                                                   String shownStock, String shownAfter) {
        BigDecimal current = new BigDecimal(stock);
        BigDecimal quantity = new BigDecimal(receipt);
        BigDecimal after = current.add(quantity);
        ItemDTO item = ItemDTO.builder().id(1L).code("A").unit("EA").maxOnHand(350).build();
        GrTransactionDTO line = GrTransactionDTO.builder().itemCode("A").warehouseCode("W")
                .unit("EA").quantity(quantity).build();
        StockLimitResult upstream = new StockLimitResult("WARN", false, List.of(
                new StockLimitResult.Violation(1L, "A", "S", "W", "EA", current, quantity,
                        after, new BigDecimal("350.0000000"), "MAX", "unformatted upstream message")));
        when(client.maximum(context, lines)).thenReturn(upstream);
        try (MockedStatic<MessageContext> messages = mockStatic(MessageContext.class)) {
            messages.when(() -> MessageContext.getMessage(eq("stock_limit.maximum"), any(Object[].class)))
                    .thenAnswer(call -> new MessageFormat(ResourceBundle.getBundle("language.message",
                            Locale.forLanguageTag("vi")).getString("stock_limit.maximum"),
                            Locale.forLanguageTag("vi")).format(call.getArgument(1, Object[].class)));
            GrStockLimitService.Check check = new GrStockLimitService.Check(new StockLimitResult.Snapshot("WARN",
                    List.of(BaseTransactionDTO.builder().itemCode("A").unit("EA").quantity(current).build())),
                    context, exchanges);
            check.maximum(line, item);
            StockLimitResult.Violation local = check.result().violations().getFirst();
            StockLimitResult.Violation remote = service.check(context, header(true), lines, false).violations().getFirst();
            assertThat(local.message()).isEqualTo("Hàng hóa A: Tổng tồn sau nhập (" + shownAfter
                    + ") vượt số lượng tồn tối đa (350). Tồn hiện tại toàn bộ kho: " + shownStock + ".")
                    .doesNotContain("Min", "Max");
            assertThat(remote.message()).isEqualTo(local.message());
            assertThat(local.afterQuantity()).isEqualByComparingTo(after);
            assertThat(remote.afterQuantity()).isEqualByComparingTo(after);
            assertThat(after).isGreaterThan(new BigDecimal("350"));
        }
    }

    private StockLimitResult result(boolean blocked) {
        return new StockLimitResult(blocked ? "BLOCK" : "WARN", blocked,
                List.of(new StockLimitResult.Violation(1L, "A", "S", "W", "EA", null, null,
                        null, null, "MAX", "Reached Max")));
    }
}
