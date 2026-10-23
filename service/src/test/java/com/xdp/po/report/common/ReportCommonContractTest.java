package com.xdp.po.report.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportGroup;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRequest;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportResponse;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRow;
import com.xdp.po.utils.ApplicationConstants.Report;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Kiểm tra contract kế thừa thực sự: JSON phẳng, generic rows, validation và paging không đổi nghĩa. */
class ReportCommonContractTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void inheritedColumnsKeepTheSameJsonShapeAndConcreteRowType() throws Exception {
        PurchaseTransactionReportRow row = PurchaseTransactionReportRow.builder()
                .rowNumber(1L)
                .documentDate(Instant.parse("2026-10-14T00:00:00Z"))
                .documentCode("INV-1")
                .referenceDocument("PKT-1")
                .itemCode("ITEM-1")
                .itemName("Hạt nhựa")
                .unit("KG")
                .unitName("Kg")
                .quantity(new BigDecimal("10"))
                .unitPrice(new BigDecimal("50000"))
                .amount(new BigDecimal("500000"))
                .currency("VND")
                .poCode("PO-1")
                .transaction(TransactionType.GR.getValue())
                .transactionType("Nhập kho")
                .lotCode("LOT-1")
                .build();
        PurchaseTransactionReportGroup group = PurchaseTransactionReportGroup.builder()
                .vendorCode("SUPPLIER-1")
                .vendorName("Nhà cung cấp 1")
                .rows(List.of(row))
                .build();
        PurchaseTransactionReportResponse response = new PurchaseTransactionReportResponse(List.of(group), 0, 20);

        JsonNode json = mapper.readTree(mapper.writeValueAsBytes(response));
        JsonNode detail = json.path("groups").get(0).path("rows").get(0);
        assertThat(detail.size()).isEqualTo(23);
        assertThat(detail.path("documentCode").asText()).isEqualTo("INV-1");
        assertThat(detail.path("itemCode").asText()).isEqualTo("ITEM-1");
        assertThat(detail.path("amount").decimalValue()).isEqualByComparingTo("500000");
        assertThat(detail.path("poCode").asText()).isEqualTo("PO-1");
        assertThat(detail.has("base")).isFalse();
        assertThat(json.path("totalElements").asLong()).isEqualTo(1);
        assertThat(json.path("totalRows").asLong()).isEqualTo(1);

        PurchaseTransactionReportGroup decoded = mapper.readValue(
                mapper.writeValueAsBytes(group),
                PurchaseTransactionReportGroup.class
        );
        assertThat(decoded.getRows().getFirst()).isInstanceOf(PurchaseTransactionReportRow.class);
        assertThat(decoded.getRows().getFirst().getAmount()).isEqualByComparingTo("500000");
        assertThat(decoded.getRows().getFirst().getDocumentDate()).isEqualTo(row.getDocumentDate());
    }

    @Test
    void dateConstraintsAndItemFiltersAreInheritedAndNormalizeWithoutMutatingTheCaller() throws Exception {
        PurchaseTransactionReportRequest original = mapper.readValue("""
                {"fromDate":"2026-10-01T00:00:00+07:00","toDate":"2026-10-31T23:59:59+07:00",
                 "itemIds":[10,null,10,20],"itemCodes":[" ITEM-1 ","ITEM-1","#"],"itemKeyword":" Hạt nhựa ","poCodes":["PO-1"]}
                """, PurchaseTransactionReportRequest.class);
        PurchaseTransactionReportRequest normalized = new PurchaseTransactionReportRequest();
        ReportFilters.copyItemFilters(original, normalized);

        assertThat(normalized.getFromDate()).isEqualTo(original.getFromDate());
        assertThat(normalized.getItemCodes()).containsExactly("ITEM-1");
        assertThat(normalized.getItemIds()).containsExactly(10L, 20L);
        assertThat(original.getItemIds()).containsExactly(10L, null, 10L, 20L);
        assertThatThrownBy(() -> ReportFilters.ids(List.of(0L))).isInstanceOf(BusinessException.class);
        assertThat(normalized.getItemKeyword()).isEqualTo("Hạt nhựa");
        assertThat(original.getItemCodes()).containsExactly(" ITEM-1 ", "ITEM-1", "#");
        assertThat(ReportFilters.uppercaseCodes(Arrays.asList(null, " gr ", "GR", "adj-in")))
                .containsExactly(TransactionType.GR.getValue(), TransactionType.ADJ_IN.getValue());

        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(new PurchaseTransactionReportRequest()))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .containsExactlyInAnyOrder("fromDate", "toDate");
        }

        ReportFilters.validatePeriod(RequestContext.of(137L, "test"), normalized,
                ValidationCode.report_purchase_transaction_invalid_request);
        assertThatThrownBy(() -> ReportFilters.validatePeriod(RequestContext.of(0L, "test"), normalized,
                ValidationCode.report_purchase_transaction_invalid_request)).isInstanceOf(BusinessException.class);
    }

    @Test
    void groupedPagingKeepsWholeGroupsTotalsAndHandlesLargeOffsets() {
        PurchaseTransactionReportGroup first = PurchaseTransactionReportGroup.builder()
                .vendorCode("A")
                .rows(List.of(PurchaseTransactionReportRow.builder().rowNumber(1L).build()))
                .build();
        PurchaseTransactionReportGroup second = PurchaseTransactionReportGroup.builder()
                .vendorCode("B")
                .rows(List.of(
                        PurchaseTransactionReportRow.builder().rowNumber(1L).build(),
                        PurchaseTransactionReportRow.builder().rowNumber(2L).build()
                ))
                .build();

        PurchaseTransactionReportResponse page = new PurchaseTransactionReportResponse(List.of(first, second), 1, 1);
        assertThat(page.getGroups()).containsExactly(second);
        assertThat(page.getGroups().getFirst().getRows()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getTotalRows()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(new PurchaseTransactionReportResponse(List.of(first), Integer.MAX_VALUE, 100).getGroups()).isEmpty();
        assertThat(ReportPaging.totalPages(Long.MAX_VALUE, 100)).isEqualTo(92_233_720_368_547_759L);
        assertThatThrownBy(() -> ReportPaging.validate(0, Report.MAX_PAGE_SIZE + 1,
                ValidationCode.report_purchase_transaction_invalid_request)).isInstanceOf(BusinessException.class);
    }
}
