package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.utils.ExpiryDates;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrReceiptExpiryServiceTest {

    private final Instant date = Instant.parse("2026-10-10T05:00:00Z");
    private final MdPoCatalog items = mock(MdPoCatalog.class);
    private final GrReceiptExpiryService service = new GrReceiptExpiryService(items, mock(GrStockLimitService.class));
    private final RequestContext context = RequestContext.builder().companyId(137L).requester("tester").requestTime(date).build();

    @Test
    void autoManufactureComputesDateAndPreservesOtherMetadata() {
        GrTransactionDTO line = line();
        line.setManufacturedAt(date);
        line.setData(Map.of("serialPolicy", Map.of("mode", "TRACKED"), "custom", "keep"));
        GrReceiptExpiryService.capture(header(true), line, null, item("MANUFACTURE_DATE"), date, true);
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.boundary(LocalDate.of(2026, 11, 9)));
        assertThat(line.getData()).containsKeys("serialPolicy", "custom", "expiryPolicy");
        assertThat(((Map<?, ?>) line.getData().get("expiryPolicy")).get("frozen")).isEqualTo(true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANUFACTURE_DATE", "MANUAL"})
    void autoRequiresTheInputNeededByTheMethod(String method) {
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(true), line(), null, item(method), date, false))
                .isInstanceOf(BusinessException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"MANUFACTURE_DATE", "MANUAL"})
    void manualSyncMayLeaveRequiredDatesForWarehouseDraft(String method) {
        GrTransactionDTO line = line();
        GrReceiptExpiryService.capture(header(false), line, null, item(method), date, true);
        assertThat(line.getExpiredAt()).isNull();
        assertThat(line.getManufacturedAt()).isNull();
        assertThat(line.getData()).containsKey("expiryPolicy");
    }

    @Test
    void transactionDateMethodUsesDocumentDateInsteadOfTransactionOrProcessingTime() {
        GrTransactionDTO line = line();
        GrHeaderDTO header = header(true);
        header.setDocumentDate(date.minusSeconds(19 * 86400));
        GrReceiptExpiryService.capture(header, line, null, item("TRANSACTION_DATE"), date.plusSeconds(86400), true);
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.calculate(header.getDocumentDate(), 30));
        assertThat(policy(line).get("transactionDate")).isEqualTo(header.getDocumentDate().toString());
        service.validateForSync(context, header, List.of(line));
    }

    @Test
    void missingDocumentDateDoesNotFallBackToTransactionDate() {
        GrHeaderDTO header = header(true);
        header.setDocumentDate(null);
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header, line(), null,
                item("TRANSACTION_DATE"), date, false))
                .isInstanceOfSatisfying(BusinessException.class, error -> {
                    assertThat(error.getCode()).isEqualTo("7604");
                    assertThat(error.getMessage()).isEqualTo("lot_master.validate.expiry.dates.transaction.required");
                });
    }

    @Test
    void changingOnlyDocumentDateRecalculatesUneditedExpiryButTransactionDateDoesNot() {
        ItemDTO item = item("TRANSACTION_DATE");
        GrHeaderDTO header = header(true);
        GrTransactionDTO stored = line();
        GrReceiptExpiryService.capture(header, stored, null, item, date, false);
        GrTransactionDTO incoming = line();
        incoming.setExpiredAt(stored.getExpiredAt());
        incoming.setData(stored.getData());

        header.setDocumentDate(date.minusSeconds(86400));
        GrReceiptExpiryService.capture(header, incoming, stored, item, date, false);
        assertThat(incoming.getExpiredAt()).isEqualTo(ExpiryDates.calculate(header.getDocumentDate(), 30));
        Instant expiry = incoming.getExpiredAt();
        header.setTransDate(date.plusSeconds(86400));
        GrReceiptExpiryService.capture(header, incoming, incoming, item, date, true);
        assertThat(incoming.getExpiredAt()).isEqualTo(expiry);
        service.validateForSync(context, header, List.of(incoming));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void directExpiredAtKeepsTheSuppliedBoundaryInBothSyncModes(boolean auto) {
        GrTransactionDTO line = line();
        Instant suppliedExpiry = Instant.parse("2026-12-10T00:00:00+07:00");
        line.setExpiredAt(suppliedExpiry);
        GrReceiptExpiryService.capture(header(auto), line, null, item("MANUAL"), date, true);
        assertThat(line.getExpiredAt()).isEqualTo(suppliedExpiry)
                .isEqualTo(Instant.parse("2026-12-09T17:00:00Z"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void expiryUpdateRetainsStoredMetadataWhenPayloadOmitsIt(boolean auto) {
        GrTransactionDTO stored = line();
        stored.setExpiredAt(Instant.parse("2026-12-09T17:00:00Z"));
        stored.setData(Map.of("custom", "keep", "serialPolicy", Map.of("mode", "TRACKED")));
        GrReceiptExpiryService.capture(header(auto), stored, null, item("MANUAL"), date, false);
        Map<String, Object> originalData = new HashMap<>(stored.getData());
        GrTransactionDTO incoming = line();
        incoming.setExpiredAt(Instant.parse("2026-12-10T17:00:00Z"));
        incoming.setData(Map.of("another", "new"));

        GrReceiptExpiryService.capture(header(auto), incoming, stored, item("MANUAL"), date, true);

        assertThat(incoming.getData()).containsEntry("custom", "keep")
                .containsEntry("serialPolicy", Map.of("mode", "TRACKED"))
                .containsEntry("another", "new").containsKey("expiryPolicy");
        assertThat(incoming.getData()).isNotSameAs(stored.getData());
        assertThat(stored.getData()).isEqualTo(originalData);
    }

    @Test
    void manualSyncStillRejectsInvalidProvidedDatesAndFormulaOverrides() {
        GrTransactionDTO futureManufacture = line();
        futureManufacture.setManufacturedAt(date.plusSeconds(86400));
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(false), futureManufacture, null,
                item("MANUFACTURE_DATE"), date, false)).isInstanceOf(BusinessException.class);
        GrTransactionDTO override = line();
        override.setExpiredAt(date.plusSeconds(86400));
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(false), override, null,
                item("TRANSACTION_DATE"), date, false)).isInstanceOf(BusinessException.class);
        GrTransactionDTO expired = line();
        expired.setExpiredAt(date.minusSeconds(1));
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(false), expired, null,
                item("MANUAL"), date, false)).isInstanceOf(BusinessException.class);
    }

    @Test
    void staleDraftNeedsExplicitRefreshButFrozenSyncDoesNotReadTheNewItem() {
        GrTransactionDTO line = line();
        ItemDTO item = item("TRANSACTION_DATE");
        GrReceiptExpiryService.capture(header(true), line, null, item, date, false);
        item.setExpiryPolicyVersion(2L);
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(true), line, line, item, date, false))
                .isInstanceOf(BusinessException.class);
        line.setRefreshExpiryPolicy(true);
        GrReceiptExpiryService.capture(header(true), line, line, item, date, true);
        service.validateForSync(context, header(true), List.of(line));
        verifyNoInteractions(items);
    }

    @Test
    void formulaExpiryWithoutItsManufactureBaseIsInvalidEvenInManualSync() {
        GrTransactionDTO line = line();
        line.setExpiredAt(date.plusSeconds(86400));
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(false), line, null,
                item("MANUFACTURE_DATE"), date, false)).isInstanceOf(BusinessException.class);
    }

    @Test
    void unmanagedItemsMayHaveNoDatesAndOldNullVersionMeansOne() {
        GrTransactionDTO line = line();
        ItemDTO item = ItemDTO.builder().id(10L).code("A").expiryManaged(false).build();
        GrReceiptExpiryService.capture(header(true), line, null, item, date, true);
        assertThat(line.getExpiredAt()).isNull();
        assertThat(((Map<?, ?>) line.getData().get("expiryPolicy")).get("expiryPolicyVersion")).isEqualTo(1L);
        item.setExpiryManaged(null);
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(false), line(), null, item, date, false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void fiveHundredItemsAreLoadedInThreeChunksBeforeValidation() {
        List<GrTransactionDTO> lines = LongStream.rangeClosed(1, 500)
                .<GrTransactionDTO>mapToObj(id -> GrTransactionDTO.builder().id(id).itemId(id).itemCode("I-" + id).build()).toList();
        when(items.itemsByIds(eq(context), anySet())).thenAnswer(call -> {
            Map<Long, ItemDTO> result = new HashMap<>();
            for (Long id : call.<java.util.Set<Long>>getArgument(1)) {
                result.put(id, ItemDTO.builder().id(id).code("I-" + id).status(1).expiryManaged(false).build());
            }
            return result;
        });
        service.validateLines(context, header(true), lines, true);
        verify(items, times(3)).itemsByIds(eq(context), argThat(ids -> ids.size() <= 200));
        verifyNoMoreInteractions(items);
        assertThat(lines).allSatisfy(line -> assertThat(line.getData()).containsKey("expiryPolicy"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void malformedSourceSnapshotIsRejectedInsteadOfOverwritten(boolean auto) {
        GrTransactionDTO line = line();
        line.setData(Map.of("expiryPolicy", "invalid", "custom", "keep"));
        assertThatThrownBy(() -> service.validateForSync(context, header(auto), List.of(line)))
                .isInstanceOf(BusinessException.class);
        assertThat(line.getData()).containsEntry("expiryPolicy", "invalid");
        verifyNoInteractions(items);
    }

    @Test
    void syncManualValidatesIncompleteFrozenSnapshotWithoutReadingItemAgain() {
        GrTransactionDTO line = line();
        GrReceiptExpiryService.capture(header(false), line, null, item("MANUFACTURE_DATE"), date, true);
        service.validateForSync(context, header(false), List.of(line));
        verifyNoInteractions(items);
        assertThat(line.getExpiredAt()).isNull();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void savesAndSubmissionRecheckPolicyButSyncKeepsTheLastFrozenVersion(boolean auto) {
        GrHeaderDTO header = header(auto);
        GrTransactionDTO line = line();
        line.setData(Map.of("custom", "keep", "serialPolicy", Map.of("tracked", true)));
        ItemDTO current = item("TRANSACTION_DATE");
        GrReceiptExpiryService.capture(header, line, null, current, date, false);
        assertThat(policy(line).get("frozen")).isEqualTo(false);
        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(1L);

        current.setExpiryDays(60);
        current.setExpiryPolicyVersion(2L);
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header, line, line, current, date, false))
                .isInstanceOf(BusinessException.class);
        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(1L);
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.calculate(date, 30));

        // Chỉ nhận cấu hình mới sau khi người dùng refresh rõ ràng trên nháp.
        line.setRefreshExpiryPolicy(true);
        GrReceiptExpiryService.capture(header, line, line, current, date, false);
        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(2L);
        assertThat(policy(line).get("frozen")).isEqualTo(false);
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.calculate(date, 60));
        line.setRefreshExpiryPolicy(false);

        current.setExpiryDays(90);
        current.setExpiryPolicyVersion(3L);
        when(items.itemsByIds(context, Set.of(10L))).thenReturn(Map.of(10L, current));
        assertThatThrownBy(() -> service.validateLines(context, header, List.of(line), true))
                .isInstanceOf(BusinessException.class);
        assertThat(policy(line).get("frozen")).isEqualTo(false);
        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(2L);
        line.setRefreshExpiryPolicy(true);
        service.validateLines(context, header, List.of(line), true);
        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(3L);
        assertThat(policy(line).get("expiryDays")).isEqualTo(90);
        assertThat(policy(line).get("frozen")).isEqualTo(true);
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.calculate(date, 90));
        assertThat(line.getData()).containsEntry("custom", "keep")
                .containsEntry("serialPolicy", Map.of("tracked", true));

        // Sau gửi duyệt, Item đổi tiếp không làm sync chụp hoặc tính lại HSD.
        current.setExpiryDays(120);
        current.setExpiryPolicyVersion(4L);
        clearInvocations(items);
        service.validateForSync(context, header, List.of(line));
        verifyNoInteractions(items);
        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(3L);
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.calculate(date, 90));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void captureUsesServerPolicyInsteadOfClientSuppliedSnapshot(boolean auto) {
        GrTransactionDTO line = line();
        line.setData(Map.of("custom", "keep", "expiryPolicy",
                Map.of("policyVersion", 99, "managed", false, "frozen", true)));

        GrReceiptExpiryService.capture(header(auto), line, null, item("TRANSACTION_DATE"), date, false);

        assertThat(policy(line).get("schemaVersion")).isEqualTo(3);
        assertThat(policy(line).get("kind")).isEqualTo("ITEM_POLICY");
        assertThat(policy(line).get("itemId")).isEqualTo(10L);
        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(1L);
        assertThat(policy(line).get("expiryManaged")).isEqualTo(true);
        assertThat(policy(line).get("expiryCalculationMethod")).isEqualTo("TRANSACTION_DATE");
        assertThat(policy(line).get("expiryDays")).isEqualTo(30);
        assertThat(policy(line).get("timezone")).isEqualTo("Asia/Ho_Chi_Minh");
        assertThat(policy(line).get("transactionDate")).isEqualTo(date.toString());
        assertThat(policy(line).get("frozen")).isEqualTo(false);
        assertThat(line.getData()).containsEntry("custom", "keep");
    }

    @Test
    void frozenSyncStillRejectsGoodsThatExpiredAfterSubmission() {
        GrTransactionDTO line = line();
        line.setExpiredAt(ExpiryDates.calculate(date, 1));
        GrReceiptExpiryService.capture(header(true), line, null, item("MANUAL"), date, true);
        RequestContext later = RequestContext.builder().companyId(137L).requester("tester")
                .requestTime(line.getExpiredAt()).build();

        assertThatThrownBy(() -> service.validateForSync(later, header(true), List.of(line)))
                .isInstanceOf(BusinessException.class);

        assertThat(policy(line).get("expiryPolicyVersion")).isEqualTo(1L);
        assertThat(policy(line).get("frozen")).isEqualTo(true);
        verifyNoInteractions(items);
    }

    @Test
    void frozenSyncRetainsTheSavedItemNameInExpiryDiagnostics() {
        GrTransactionDTO line = line();
        line.setItemName("Vật tư đã lưu");
        line.setExpiredAt(ExpiryDates.calculate(date, 1));
        GrReceiptExpiryService.capture(header(true), line, null, item("MANUAL"), date, true);
        RequestContext later = RequestContext.builder().companyId(137L).requester("tester")
                .requestTime(line.getExpiredAt()).build();

        assertThatThrownBy(() -> service.validateForSync(later, header(true), List.of(line)))
                .isInstanceOfSatisfying(BusinessException.class, error -> {
                    assertThat(error.getCode()).isEqualTo("7605");
                    assertThat(error.getMessage()).isEqualTo("lot_master.validate.expiry.receipt.expired");
                    assertThat(error.getArgs()[0]).isEqualTo("A - Vật tư đã lưu");
                });
        verifyNoInteractions(items);
    }

    @ParameterizedTest
    @CsvSource({"1,true", "1,false", "2,true", "2,false"})
    void syncAcceptsLegacyFrozenNamesWithoutReadingCurrentItemOrRewritingData(int schema, boolean auto) {
        GrTransactionDTO line = line();
        line.setData(Map.of("custom", "keep", "serialPolicy", Map.of("tracked", true)));
        GrReceiptExpiryService.capture(header(auto), line, null, item("TRANSACTION_DATE"), date, true);
        Map<String, Object> legacy = new HashMap<>();
        policy(line).forEach((key, value) -> legacy.put(key.toString(), value));
        legacy.put("schemaVersion", schema);
        legacy.put("managed", legacy.remove("expiryManaged"));
        legacy.put("method", legacy.remove("expiryCalculationMethod"));
        legacy.put("days", legacy.remove("expiryDays"));
        legacy.put("policyVersion", legacy.remove("expiryPolicyVersion"));
        if (schema == 1) {
            legacy.remove("kind");
        }
        line.getData().put("expiryPolicy", legacy);
        Map<String, Object> original = new HashMap<>(legacy);

        service.validateForSync(context, header(auto), List.of(line));

        verifyNoInteractions(items);
        assertThat(policy(line)).isEqualTo(original);
        assertThat(line.getData()).containsEntry("custom", "keep")
                .containsEntry("serialPolicy", Map.of("tracked", true));
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.calculate(date, 30));
    }

    private static Map<?, ?> policy(GrTransactionDTO line) {
        return (Map<?, ?>) line.getData().get("expiryPolicy");
    }

    private GrHeaderDTO header(boolean auto) {
        return GrHeaderDTO.builder().id(1000L).transType("GR-PO").syncAuto(auto)
                .transDate(date).documentDate(date).build();
    }

    private static GrTransactionDTO line() {
        return GrTransactionDTO.builder().id(100L).itemId(10L).itemCode("A").build();
    }

    private static ItemDTO item(String method) {
        return ItemDTO.builder().id(10L).code("A").status(1).expiryManaged(true).expiryPolicyVersion(1L)
                .expiryCalculationMethod(method).expiryDays("MANUAL".equals(method) ? null : 30).build();
    }
}
