package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.utils.ExpiryDates;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrReceiptExpiryServiceTest {

    private final Instant date = Instant.parse("2026-10-10T05:00:00Z");
    private final SharedItemAPI items = mock(SharedItemAPI.class);
    private final GrReceiptExpiryService service = new GrReceiptExpiryService(items);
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
    void transactionDateUsesDocumentDateInsteadOfKafkaOrProcessingTime() {
        GrTransactionDTO line = line();
        GrReceiptExpiryService.capture(header(true), line, null, item("TRANSACTION_DATE"), date.plusSeconds(86400), true);
        assertThat(line.getExpiredAt()).isEqualTo(ExpiryDates.calculate(date, 30));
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
        assertThat(((Map<?, ?>) line.getData().get("expiryPolicy")).get("policyVersion")).isEqualTo(1L);
        item.setExpiryManaged(null);
        assertThatThrownBy(() -> GrReceiptExpiryService.capture(header(false), line(), null, item, date, false))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void fiveHundredItemsAreLoadedInThreeChunksBeforeValidation() {
        List<GrTransactionDTO> lines = LongStream.rangeClosed(1, 500)
                .<GrTransactionDTO>mapToObj(id -> GrTransactionDTO.builder().id(id).itemId(id).itemCode("I-" + id).build()).toList();
        when(items.findMapByIds(eq(context), anySet())).thenAnswer(call -> {
            Map<Long, ItemDTO> result = new HashMap<>();
            for (Long id : call.<java.util.Set<Long>>getArgument(1)) {
                result.put(id, ItemDTO.builder().id(id).code("I-" + id).status(1).expiryManaged(false).build());
            }
            return result;
        });
        service.validateLines(context, header(true), lines, true);
        verify(items, times(3)).findMapByIds(eq(context), argThat(ids -> ids.size() <= 200));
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

    private GrHeaderDTO header(boolean auto) {
        return GrHeaderDTO.builder().id(1000L).transType("GR-PO").syncAuto(auto).transDate(date).build();
    }

    private static GrTransactionDTO line() {
        return GrTransactionDTO.builder().id(100L).itemId(10L).itemCode("A").build();
    }

    private static ItemDTO item(String method) {
        return ItemDTO.builder().id(10L).code("A").status(1).expiryManaged(true).expiryPolicyVersion(1L)
                .expiryCalculationMethod(method).expiryDays("MANUAL".equals(method) ? null : 30).build();
    }
}
