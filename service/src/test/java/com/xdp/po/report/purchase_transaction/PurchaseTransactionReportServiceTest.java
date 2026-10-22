package com.xdp.po.report.purchase_transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.dto.PageResponse;
import com.xdp.po.utils.ApplicationConstants.Report;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.report.purchase_transaction.client.PurchaseTransactionReportClient;
import com.xdp.po.report.purchase_transaction.dto.*;
import com.xdp.po.report.purchase_transaction.repository.PurchaseSourceReportRepository;
import com.xdp.po.report.purchase_transaction.repository.PurchaseSourceReportRepository.PurchaseSource;
import com.xdp.po.report.purchase_transaction.service.PurchaseTransactionReportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PurchaseTransactionReportServiceTest {
    private final RequestContext context = RequestContext.of(137L, "report-test");
    private final PurchaseSourceReportRepository repository = mock(PurchaseSourceReportRepository.class);
    private final PurchaseTransactionReportClient client = mock(PurchaseTransactionReportClient.class);
    private final PurchaseTransactionReportService service = new PurchaseTransactionReportService(repository, client, messages());

    @AfterEach
    void resetLocale() { LocaleContextHolder.resetLocaleContext(); }

    @Test
    void transactionLabelsAndErrorMessagesAreAvailableInEnglishVietnameseAndLao() {
        given(List.of(movement(1L, "GR-A", "GR", "10", "500000")), List.of(source(1L, "GR-A", "A", "PO-1")));
        List<String> locales = List.of("en", "vi", "lo");
        List<String> labels = List.of("Goods receipt", "Nhập kho", "ຮັບເຂົ້າສາງ");
        ResourceBundleMessageSource bundle = messages();
        for (int index = 0; index < locales.size(); index++) {
            Locale locale = Locale.forLanguageTag(locales.get(index));
            LocaleContextHolder.setLocale(locale);
            assertThat(service.export(context, request()).getFirst().getRows().getFirst().getTransactionType()).isEqualTo(labels.get(index));
            assertThat(bundle.getMessage("report.purchase_transaction.invalid_source", null, locale))
                    .doesNotContain("report.purchase_transaction");
        }
    }

    private static ResourceBundleMessageSource messages() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("language/message");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        return source;
    }

    @Test
    void receiptWithPoButWithoutSupplierKeepsItsValuesInLocalizedUnspecifiedGroup() {
        given(List.of(movement(1L, "GR-A", "GR", "10", "500000")), List.of(source(1L, "GR-A", null, "PO-1")));
        LocaleContextHolder.setLocale(Locale.forLanguageTag("vi"));
        PurchaseTransactionReportGroup group = service.export(context, request()).getFirst();
        assertThat(group.getVendorCode()).isNull();
        assertThat(group.getVendorName()).isEqualTo("Chưa xác định nhà cung cấp");
        assertThat(group.getRows().getFirst().getAmount()).isEqualByComparingTo("500000");
        assertThat(group.getRows().getFirst().getPoCode()).isEqualTo("PO-1");
        verify(client).vendors(context, Set.of());
    }

    @Test
    void excludesReceiptsAndRelatedAdjustmentsAndTransfersWithoutPoEvenWhenSupplierExists() {
        given(List.of(
                        movement(1L, "GR-A", "GR", "10", "500000"),
                        movement(2L, "GR-B", "ADJ-IN", "0", "22000"),
                        transfer("SOURCE", 101L),
                        transfer("TARGET", 102L)
                ),
                List.of(
                        source(1L, "GR-A", "A", null),
                        source(2L, "GR-B", "B", " "),
                        source(501L, "GR-A", "A", null)
                ));

        PurchaseTransactionReportResponse result = service.search(context, request(), 0, 20);

        assertThat(result.getGroups()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalRows()).isZero();
        verify(client, never()).vendors(any(), any());
        verify(client, never()).unitNames(any());
    }

    @Test
    void allocatesAcrossPoAndNonPoLotsBeforeRemovingTheNonPoShare() {
        // Một dòng điều chỉnh 100 chia theo lượng 4:6; phần có PO chỉ được nhận 40, không phải 100.
        PurchaseTransactionMovement withPo = new PurchaseTransactionMovement(
                10L, 11L, Instant.parse("2026-10-14T00:00:00Z"), "ADJ-1", "ADJ-1",
                "ADJ-IN", false, "GR-A", 101L, 1, "SPN001", "Hạt nhựa", "LOT-A", null,
                "KG", new BigDecimal("4"), new BigDecimal("10"), new BigDecimal("100"), "VND"
        );
        PurchaseTransactionMovement withoutPo = new PurchaseTransactionMovement(
                10L, 12L, withPo.documentDate(), "ADJ-1", "ADJ-1",
                "ADJ-IN", false, "GR-B", 102L, 1, "SPN001", "Hạt nhựa", "LOT-B", null,
                "KG", new BigDecimal("6"), new BigDecimal("10"), new BigDecimal("100"), "VND"
        );
        given(List.of(withPo, withoutPo), List.of(
                source(101L, "GR-A", "A", "PO-1"),
                source(102L, "GR-B", "B", null)
        ));

        PurchaseTransactionReportResponse result = service.search(context, request(), 0, 20);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getTotalRows()).isEqualTo(1);
        PurchaseTransactionReportRow row = result.getGroups().getFirst().getRows().getFirst();
        assertThat(row.getPoCode()).isEqualTo("PO-1");
        assertThat(row.getQuantity()).isEqualByComparingTo("4");
        assertThat(row.getAmount()).isEqualByComparingTo("40");
        assertThat(row.getUnitPrice()).isEqualByComparingTo("10");
        verify(client).vendors(context, Set.of("A"));
    }

    @Test
    void groupsWholeSuppliersAndNumbersRowsWhilePreservingValueOnlyAdjustments() {
        PurchaseTransactionMovement receipt = movement(1L, "GR-A", "GR", "10", "500000");
        PurchaseTransactionMovement increase = movement(2L, "GR-A", "ADJ-IN", "0", "22000");
        PurchaseTransactionMovement decrease = movement(3L, "GR-B", "ADJ-OUT", "0", "-15000");
        given(List.of(receipt, increase, decrease), List.of(source(1L, "GR-A", "A", "PO-1"),
                source(2L, "GR-A", "A", "PO-1"), source(3L, "GR-B", "B", "PO-2")));

        PurchaseTransactionReportResponse result = service.search(context, request(), 0, 1);
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getTotalRows()).isEqualTo(3);
        assertThat(result.getGroups()).hasSize(1);
        List<PurchaseTransactionReportRow> rows = result.getGroups().getFirst().getRows();
        assertThat(rows).extracting(PurchaseTransactionReportRow::getRowNumber).containsExactly(1L, 2L);
        assertThat(rows.get(1).getQuantity()).isEqualByComparingTo("0");
        assertThat(rows.get(1).getUnitPrice()).isNull();
        assertThat(rows.get(1).getAmount()).isEqualByComparingTo("22000");
        assertThat(rows.getFirst().getUnitName()).isEqualTo("Kilogram");
        assertThat(rows.getFirst().getSerialNumbers()).isEqualTo("SER-01, SER-02");
        verify(client).movements(eq(context), any());
        verify(repository).findSources(137L, Set.of(1L, 2L, 3L), Set.of("GR-A", "GR-B"));
        verify(client).vendors(context, Set.of("A", "B"));
        verify(client).unitNames(context);
    }

    @Test
    void poFilterAlsoAppliesToAdjustmentsThroughReceiptSourceBeforePaging() {
        given(List.of(movement(1L, "GR-A", "GR", "10", "500000"),
                        movement(2L, "GR-B", "ADJ-OUT", "0", "-15000")),
                List.of(source(1L, "GR-A", "A", "PO-1"), source(2L, "GR-B", "B", "PO-2")));
        PurchaseTransactionReportRequest filter = request();
        filter.setPoCodes(List.of(" PO-2 "));
        PurchaseTransactionReportResponse result = service.search(context, filter, 0, 10);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getGroups().getFirst().getVendorCode()).isEqualTo("B");
        assertThat(result.getGroups().getFirst().getRows().getFirst().getAmount()).isEqualByComparingTo("-15000");
        verify(client).vendors(context, Set.of("B"));
    }

    @Test
    void multiplePoCodesMatchExactlyAsAnOrListAndKeepTheCallerRequest() {
        given(List.of(
                        movement(1L, "GR-A", "GR", "10", "500000"),
                        movement(2L, "GR-B", "ADJ-OUT", "0", "15000"),
                        movement(3L, "GR-C", "GR", "1", "100")
                ),
                List.of(source(1L, "GR-A", "A", "PO-1"), source(2L, "GR-B", "B", "PO-2"),
                        source(3L, "GR-C", "C", "PO-10")));
        PurchaseTransactionReportRequest filter = request();
        filter.setPoCodes(List.of(" PO-1 ", "PO-2", "PO-1", "#", " "));

        PurchaseTransactionReportResponse result = service.search(context, filter, 0, 20);

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getTotalRows()).isEqualTo(2);
        assertThat(result.getGroups().stream().flatMap(group -> group.getRows().stream()))
                .extracting(PurchaseTransactionReportRow::getPoCode)
                .containsExactlyInAnyOrder("PO-1", "PO-2");
        assertThat(filter.getPoCodes()).containsExactly(" PO-1 ", "PO-2", "PO-1", "#", " ");
        verify(client).vendors(context, Set.of("A", "B"));
    }

    @Test
    void vendorCodesApplyAsAnExactOrListAndCombineWithPoCodesBeforePaging() {
        given(List.of(
                        movement(1L, "GR-A", "GR", "10", "500000"),
                        movement(2L, "GR-B", "ADJ-OUT", "0", "15000"),
                        movement(3L, "GR-C", "GR", "1", "100"),
                        movement(4L, "GR-D", "GR", "1", "100")
                ),
                List.of(source(1L, "GR-A", "A", "PO-1"), source(2L, "GR-B", "B", "PO-2"),
                        source(3L, "GR-C", "B10", "PO-2"), source(4L, "GR-D", "B", "PO-3")));
        PurchaseTransactionReportRequest filter = request();
        filter.setVendorCodes(java.util.Arrays.asList(" B ", "A", "B", "#", null, " "));
        filter.setPoCodes(List.of("PO-2"));

        PurchaseTransactionReportResponse result = service.search(context, filter, 0, 1);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getGroups()).singleElement().satisfies(group -> {
            assertThat(group.getVendorCode()).isEqualTo("B");
            assertThat(group.getRows()).singleElement().satisfies(row -> {
                assertThat(row.getPoCode()).isEqualTo("PO-2");
                assertThat(row.getAmount()).isEqualByComparingTo("-15000");
            });
        });
        assertThat(filter.getVendorCodes()).containsExactly(" B ", "A", "B", "#", null, " ");
        verify(client).vendors(context, Set.of("B"));
        assertThat(service.export(context, filter)).hasSize(1);
    }

    @Test
    void vendorFilterExcludesUnspecifiedSuppliersAndKeepsOnlyTheSelectedLotAllocation() {
        PurchaseTransactionMovement first = movement(1L, "GR-A", "ADJ-IN", "4", "100");
        PurchaseTransactionMovement second = new PurchaseTransactionMovement(
                first.transactionId(), 2L, first.documentDate(), first.documentCode(), first.referenceDocument(),
                first.transaction(), false, "GR-B", 2L, 1, first.itemCode(), first.itemName(), "LOT-B", null,
                first.unit(), new BigDecimal("6"), first.unitCost(), first.transactionAmount(), first.currency()
        );
        given(List.of(first, second, movement(3L, "GR-C", "GR", "1", "1")),
                List.of(source(1L, "GR-A", "A", "PO-1"), source(2L, "GR-B", "B", "PO-2"),
                        source(3L, "GR-C", null, "PO-3")));
        PurchaseTransactionReportRequest filter = request();
        filter.setVendorCodes(List.of("A"));

        List<PurchaseTransactionReportGroup> result = service.export(context, filter);
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getRows()).singleElement().satisfies(row -> {
            assertThat(row.getQuantity()).isEqualByComparingTo("4");
            assertThat(row.getAmount()).isEqualByComparingTo("40");
        });
    }

    @Test
    void itemIdsUseStoredGrIdentityAndAreNormalizedWithoutChangingTheCaller() {
        given(List.of(movement(1L, "GR-A", "GR", "1", "100"), movement(2L, "GR-B", "GR", "2", "200")),
                List.of(new PurchaseSource(1L, "GR-A", "A", "PO-1", 10L),
                        new PurchaseSource(2L, "GR-B", "B", "PO-2", 20L)));
        PurchaseTransactionReportRequest filter = request();
        filter.setItemIds(java.util.Arrays.asList(20L, null, 20L));
        filter.setItemCodes(List.of(" SPN001 "));

        PurchaseTransactionReportResponse result = service.search(context, filter, 0, 20);

        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getGroups()).singleElement().satisfies(group -> assertThat(group.getVendorCode()).isEqualTo("B"));
        ArgumentCaptor<PurchaseTransactionReportRequest> captured = ArgumentCaptor.forClass(PurchaseTransactionReportRequest.class);
        verify(client).movements(eq(context), captured.capture());
        assertThat(captured.getValue().getItemIds()).containsExactly(20L);
        assertThat(captured.getValue().getItemCodes()).containsExactly("SPN001");
        assertThat(filter.getItemIds()).containsExactly(20L, null, 20L);
    }

    @Test
    void vendorIdsAreResolvedByMdAfterPoScopeAndBeforePagingAndExport() {
        given(List.of(movement(1L, "GR-A", "GR", "1", "100"), movement(2L, "GR-B", "GR", "2", "200")),
                List.of(source(1L, "GR-A", "A", "PO-1"), source(2L, "GR-B", "B", "PO-2")));
        com.xdp.md.sdk.dto.scm.VendorDTO first = new com.xdp.md.sdk.dto.scm.VendorDTO();
        first.setId(100L);
        com.xdp.md.sdk.dto.scm.VendorDTO second = new com.xdp.md.sdk.dto.scm.VendorDTO();
        second.setId(200L);
        when(client.vendors(context, Set.of("A", "B"))).thenReturn(Map.of("A", first, "B", second));
        PurchaseTransactionReportRequest filter = request();
        filter.setVendorIds(List.of(200L, 200L));
        filter.setVendorCodes(List.of("A", "B"));

        PurchaseTransactionReportResponse result = service.search(context, filter, 0, 1);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getTotalRows()).isEqualTo(1);
        assertThat(result.getGroups()).singleElement().satisfies(group -> assertThat(group.getVendorCode()).isEqualTo("B"));
        assertThat(service.export(context, filter)).singleElement()
                .satisfies(group -> assertThat(group.getVendorCode()).isEqualTo("B"));
        assertThat(filter.getVendorIds()).containsExactly(200L, 200L);
    }

    @Test
    void unmatchedVendorIdsDoNotBroadenTheReportOrLoadUnits() {
        given(List.of(movement(1L, "GR-A", "GR", "1", "100")), List.of(source(1L, "GR-A", "A", "PO-1")));
        PurchaseTransactionReportRequest filter = request();
        filter.setVendorIds(List.of(999L));

        assertThat(service.export(context, filter)).isEmpty();
        verify(client, never()).unitNames(any());
    }

    @Test
    void invalidReportItemOrVendorIdsAreRejectedBeforeIo() {
        PurchaseTransactionReportRequest filter = request();
        filter.setItemIds(List.of(0L));
        assertThatThrownBy(() -> service.export(context, filter)).isInstanceOf(BusinessException.class);
        filter.setItemIds(List.of());
        filter.setVendorIds(List.of(-1L));
        assertThatThrownBy(() -> service.export(context, filter)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(repository, client);
    }

    @Test
    void poCodeOptionsNormalizeKeywordsAndOnlyReadTheLocalRepository() {
        PageResponse<String> page = new PageResponse<>();
        page.setContent(List.of("PO-1", "PO-2"));
        page.setPage(1);
        page.setPageSize(2);
        page.setTotal(4L);
        when(repository.findPoCodes(137L, "po-", 1, 2)).thenReturn(page);

        assertThat(service.poCodes(context, " po- ", 1, 2)).isSameAs(page);
        service.poCodes(context, " # ", 0, 20);
        service.poCodes(context, null, 0, 20);

        verify(repository).findPoCodes(137L, "po-", 1, 2);
        verify(repository, times(2)).findPoCodes(137L, "", 0, 20);
        verifyNoInteractions(client);
    }

    @Test
    void poCodeOptionsRejectInvalidCompanyAndPagingBeforeIo() {
        assertThatThrownBy(() -> service.poCodes(null, "", 0, 20))
                .isInstanceOfSatisfying(BusinessException.class,
                        failure -> assertThat(failure.getCode()).isEqualTo(ValidationCode.request_invalid.getCode()));
        assertThatThrownBy(() -> service.poCodes(RequestContext.of(0L, "test"), "", 0, 20))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.poCodes(context, "", -1, 20))
                .isInstanceOfSatisfying(BusinessException.class,
                        failure -> assertThat(failure.getCode()).isEqualTo(ValidationCode.request_invalid.getCode()));
        assertThatThrownBy(() -> service.poCodes(context, "", 0, 0)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.poCodes(context, "", 0, 101)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(repository, client);
    }

    @Test
    void emptyPageRetainsTotalsAndDoesNotCutSupplierDetails() {
        given(List.of(movement(1L, "GR-A", "GR", "10", "500000")),
                List.of(source(1L, "GR-A", "A", "PO-1")));
        PurchaseTransactionReportResponse result = service.search(context, request(), Integer.MAX_VALUE, 100);
        assertThat(result.getGroups()).isEmpty();
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getTotalRows()).isEqualTo(1);
    }

    @Test
    void identicalBusinessMovementsAreNotDeduplicated() {
        PurchaseTransactionMovement first = movement(1L, "GR-A", "GR", "10", "500000");
        PurchaseTransactionMovement second = new PurchaseTransactionMovement(1L, 2L, first.documentDate(), first.documentCode(), first.referenceDocument(),
                first.transaction(), first.reversal(), first.sourceGrCode(), first.sourceGrTransactionId(), 1, first.itemCode(), first.itemName(),
                first.lotCode(), first.serialNumbers(), first.unit(), first.quantity(), first.unitCost(), first.transactionAmount(), first.currency());
        given(List.of(first, second), List.of(source(1L, "GR-A", "A", "PO-1")));
        assertThat(service.export(context, request()).getFirst().getRows()).hasSize(2);
    }

    @Test
    void rejectsSourceIdThatBelongsToAnotherReceiptCode() {
        given(List.of(movement(1L, "GR-A", "GR", "10", "500000")), List.of(source(1L, "GR-B", "A", "PO-1")));
        assertThatThrownBy(() -> service.export(context, request())).isInstanceOf(BusinessException.class);
        verify(client, never()).vendors(any(), any());
    }

    @Test
    void rejectsAmbiguousManualLotInsteadOfAssigningOneSupplier() {
        PurchaseTransactionMovement row = movement(1L, "GR-A", "ADJ-IN", "0", "22000");
        PurchaseTransactionMovement ambiguous = new PurchaseTransactionMovement(row.transactionId(), row.movementId(), row.documentDate(), row.documentCode(),
                row.referenceDocument(), row.transaction(), row.reversal(), row.sourceGrCode(), row.sourceGrTransactionId(), 2,
                row.itemCode(), row.itemName(), row.lotCode(), row.serialNumbers(), row.unit(), row.quantity(), row.unitCost(), row.transactionAmount(), row.currency());
        when(client.movements(eq(context), any())).thenReturn(List.of(ambiguous));
        assertThatThrownBy(() -> service.export(context, request())).isInstanceOf(BusinessException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void validatesRequiredDatesTenantAndPagingBeforeAnyIo() {
        PurchaseTransactionReportRequest missing = request(); missing.setFromDate(null);
        PurchaseTransactionReportRequest reversed = request(); reversed.setToDate(reversed.getFromDate().minusSeconds(1));
        assertThatThrownBy(() -> service.search(context, missing, 0, 20)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(context, reversed, 0, 20)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(RequestContext.of(0L, "test"), request(), 0, 20)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(context, request(), -1, 20)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(context, request(), 0, 101)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(context, request(), 0, 0)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(repository, client);
    }

    @Test
    void normalizesFiltersWithoutChangingCallerRequest() {
        when(client.movements(eq(context), any())).thenReturn(List.of());
        PurchaseTransactionReportRequest request = request(); request.setTransactions(List.of(" gr ", "GR", "adj-in"));
        request.setItemCodes(List.of("#", " ITEM-1 ", "ITEM-1")); request.setItemKeyword(" Hạt nhựa ");
        service.export(context, request);
        ArgumentCaptor<PurchaseTransactionReportRequest> capture = ArgumentCaptor.forClass(PurchaseTransactionReportRequest.class);
        verify(client).movements(eq(context), capture.capture());
        assertThat(capture.getValue().getTransactions()).containsExactly("GR", "ADJ-IN");
        assertThat(capture.getValue().getItemCodes()).containsExactly("ITEM-1");
        assertThat(capture.getValue().getItemKeyword()).isEqualTo("Hạt nhựa");
        assertThat(request.getTransactions()).containsExactly(" gr ", "GR", "adj-in");
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsUnsupportedTransactionAndPropagatesSourceFailure() {
        PurchaseTransactionReportRequest filter = request(); filter.setTransactions(List.of("GI"));
        assertThatThrownBy(() -> service.export(context, filter)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(client, repository);
        when(client.movements(eq(context), any())).thenThrow(new IllegalStateException("source failed"));
        assertThatThrownBy(() -> service.export(context, request())).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void transferKeepsPoSupplierAndGlReferenceAndTranslatesBothDirectionsInAllThreeLanguages() {
        PurchaseTransactionMovement out = transfer("SOURCE", 101L);
        PurchaseTransactionMovement in = transfer("TARGET", 102L);
        given(List.of(out, in), List.of(source(501L, "GR-A", "A", "PO-1")));
        for (String language : List.of("en", "vi", "lo")) {
            LocaleContextHolder.setLocale(Locale.forLanguageTag(language));
            List<PurchaseTransactionReportRow> rows = service.export(context, request()).getFirst().getRows();
            assertThat(rows).hasSize(2).allMatch(row -> "PO-1".equals(row.getPoCode()) && "GL-TR1".equals(row.getGlDocumentCode()));
            assertThat(rows.getFirst().getTransactionType()).isNotBlank().isNotEqualTo(rows.getLast().getTransactionType());
            assertThat(rows.getFirst().getAmount()).isEqualByComparingTo("-100");
            assertThat(rows.getLast().getAmount()).isEqualByComparingTo("100");
            assertThat(rows.getFirst().getMovementDirection()).isEqualTo("SOURCE");
            assertThat(rows.getFirst().getRelatedWarehouseCode()).isEqualTo("WH2");
        }
    }

    private PurchaseTransactionMovement transfer(String direction, Long movementId) {
        return new PurchaseTransactionMovement(30L, movementId, Instant.parse("2026-10-14T00:00:00Z"),
                "TR1", "TR1", "TRANSFER", false, "GR-A", 501L, 1, "SPN001", "Hạt nhựa", "LOT", null,
                "KG", new BigDecimal("5"), new BigDecimal("20"), new BigDecimal("100"), "VND", "GL-TR1", direction,
                "WH1", "One", "WH2", "Two");
    }

    @Test
    void defaultsUseTheCentralTransactionScopeForTheInventoryBatch() {
        when(client.movements(eq(context), any())).thenReturn(List.of());
        service.export(context, request());

        ArgumentCaptor<PurchaseTransactionReportRequest> capture = ArgumentCaptor.forClass(PurchaseTransactionReportRequest.class);
        verify(client).movements(eq(context), capture.capture());
        assertThat(capture.getValue().getTransactions()).containsExactlyElementsOf(Report.PURCHASE_TRANSACTION_TYPES);
    }
    private void given(List<PurchaseTransactionMovement> movements, List<PurchaseSource> sources) {
        when(client.movements(eq(context), any())).thenReturn(movements);
        when(repository.findSources(eq(137L), any(), any())).thenReturn(sources);
        when(client.vendors(eq(context), any())).thenReturn(Map.of());
        when(client.unitNames(context)).thenReturn(Map.of("KG", "Kilogram"));
    }

    private PurchaseSource source(Long id, String gr, String vendor, String po) {
        return new PurchaseSource(id, gr, vendor, po);
    }

    private PurchaseTransactionReportRequest request() {
        PurchaseTransactionReportRequest request = new PurchaseTransactionReportRequest();
        request.setFromDate(Instant.parse("2026-10-01T00:00:00Z"));
        request.setToDate(Instant.parse("2026-10-31T23:59:59Z"));
        return request;
    }

    private PurchaseTransactionMovement movement(Long id, String gr, String type, String quantity, String amount) {
        return new PurchaseTransactionMovement(id, id, Instant.parse("2026-10-14T00:00:00Z"), "DOC", "PKT-0011", type, false,
                gr, id, 1, "SPN001", "Hạt nhựa", "LOT01/10/2026", "SER-01, SER-02", "KG",
                new BigDecimal(quantity), new BigDecimal("50000"), new BigDecimal(amount).abs(), "VND");
    }
}
