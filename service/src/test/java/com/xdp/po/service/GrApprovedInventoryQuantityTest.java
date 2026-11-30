package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.po.dto.GrInventoryProgressDTO.Line;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.integration.InvRefClient;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.model.GrHeader;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class GrApprovedInventoryQuantityTest {
    private final RequestContext context = RequestContext.of(137L, "tester");
    private final InvRefClient inventory = mock(InvRefClient.class);
    private final RefUsageRepo usages = mock(RefUsageRepo.class);
    private final RefUsagePoService service = new RefUsagePoService(inventory, usages,
            mock(PrTransactionRepo.class), mock(PoTransactionRepo.class), mock(GrTransactionRepo.class),
            mock(MdPoCatalog.class), mock(EntityReferenceResolver.class));
    private final ItemDTO item = ItemDTO.builder().id(20L).code("ITEM").unit("KG").exchanges(List.of(
            ItemExchangeDTO.builder().fromUnit("TAN").toUnit("KG").rate(new BigDecimal("1000")).build())).build();

    @Test
    void serviceExposesShortInvQuantityFieldName() {
        GrTransactionDTO gr = source(10L, "GR-1", "100", "KG");
        gr.setApprovedInvQuantity(new BigDecimal("50.12345678"));
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        JsonNode serviceJson = mapper.valueToTree(gr);
        assertThat(serviceJson.get("approvedInvQuantity").decimalValue()).isEqualByComparingTo("50.12345678");
        assertThat(serviceJson.has("approvedInventoryQuantity")).isFalse();
    }

    @Test
    void approvedPartialThenCompleteReceiptsAccumulateWithoutChangingGrOrUsage() {
        GrTransactionDTO gr = source(10L, "GR-1", "100", "KG");
        ReferenceQuantityDTO usage = mock(ReferenceQuantityDTO.class);
        gr.setReferenceQuantity(usage);
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1")))
                .thenReturn(Map.of("GR-1", List.of()),
                        Map.of("GR-1", List.of(receipt(10L, "KG", "50"))),
                        Map.of("GR-1", List.of(receipt(10L, "KG", "80"))),
                        Map.of("GR-1", List.of(receipt(10L, "KG", "100"))));
        for (String expected : List.of("0", "50", "80", "100")) {
            enrich(List.of(gr), Set.of("GR-1"));
            assertThat(gr.getApprovedInvQuantity()).isEqualByComparingTo(expected);
            assertThat(gr.getQuantity()).isEqualByComparingTo("100");
            assertThat(gr.getReferenceQuantity()).isSameAs(usage);
        }
        verifyNoInteractions(usages);
    }

    @Test
    void canceledReceiptDisappearsFromSnapshotAndRestoresRemaining() {
        GrTransactionDTO gr = source(10L, "GR-1", "100", "KG");
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1")))
                .thenReturn(Map.of("GR-1", List.of(receipt(10L, "KG", "60"))), Map.of("GR-1", List.of()));
        enrich(List.of(gr), Set.of("GR-1"));
        assertThat(gr.getApprovedInvQuantity()).isEqualByComparingTo("60");
        enrich(List.of(gr), Set.of("GR-1"));
        assertThat(gr.getApprovedInvQuantity()).isEqualByComparingTo("0");
    }

    @Test
    void manySourcesSameItemAndSplitReceiptsNeverMultiplyOrCrossGrCodes() {
        GrTransactionDTO first = source(10L, "GR-1", "100", "KG");
        GrTransactionDTO second = source(11L, "GR-2", "200", "KG");
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1", "GR-2")))
                .thenReturn(Map.of("GR-1", List.of(receipt(10L, "KG", "30"), receipt(10L, "KG", "20"),
                                receipt(999L, "KG", "1000")),
                        "GR-2", List.of(receipt(11L, "KG", "70"), receipt(10L, "KG", "1000"))));
        enrich(List.of(first, second), Set.of("GR-1", "GR-2"));
        assertThat(first.getApprovedInvQuantity()).isEqualByComparingTo("50");
        assertThat(second.getApprovedInvQuantity()).isEqualByComparingTo("70");
        verify(inventory, times(1)).approvedInventoryQuantities(context, Set.of("GR-1", "GR-2"));
    }

    @Test
    void convertsThroughBaseAndKeepsEightDecimalsWithoutReverseEdge() {
        GrTransactionDTO gr = source(10L, "GR-1", "1", "TAN");
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1")))
                .thenReturn(Map.of("GR-1", List.of(receipt(10L, "KG", "123.456789"),
                        receipt(10L, "TAN", "0.1"))));
        enrich(List.of(gr), Set.of("GR-1"));
        assertThat(gr.getApprovedInvQuantity()).isEqualByComparingTo("0.22345679");
    }

    @Test
    void draftGrOrOtherTypeNotEnrichedAndNoInventoryRequestWithoutApprovedGr() {
        GrTransactionDTO draft = source(10L, "GR-DRAFT", "100", "KG");
        enrich(List.of(draft), Set.of());
        assertThat(draft.getApprovedInvQuantity()).isNull();
        verifyNoInteractions(inventory);
    }

    @Test
    void mixedPageOnlyEnrichesApprovedHeaders() {
        GrTransactionDTO approved = source(10L, "GR-1", "100", "KG");
        GrTransactionDTO draft = source(11L, "GR-DRAFT", "200", "KG");
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1")))
                .thenReturn(Map.of("GR-1", List.of(receipt(10L, "KG", "50"))));
        enrich(List.of(approved, draft), Set.of("GR-1"));
        assertThat(approved.getApprovedInvQuantity()).isEqualByComparingTo("50");
        assertThat(draft.getApprovedInvQuantity()).isNull();
    }

    @Test
    void pendingDataMissingExchangeAndSourceFailureCannotBecomeFakeZero() {
        GrTransactionDTO gr = source(10L, "GR-1", "100", "KG");
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1")))
                .thenReturn(Map.of("GR-1", List.of(new Line(10L, "KG", 2, BigDecimal.TEN))));
        assertThatThrownBy(() -> enrich(List.of(gr), Set.of("GR-1"))).isInstanceOf(BusinessException.class);
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1")))
                .thenReturn(Map.of("GR-1", List.of(receipt(10L, "BOX", "10"))));
        assertThatThrownBy(() -> enrich(List.of(gr), Set.of("GR-1"))).isInstanceOf(BusinessException.class);
        when(inventory.approvedInventoryQuantities(context, Set.of("GR-1")))
                .thenThrow(new BusinessException("Inventory unavailable"));
        assertThatThrownBy(() -> enrich(List.of(gr), Set.of("GR-1"))).isInstanceOf(BusinessException.class);
        assertThat(gr.getApprovedInvQuantity()).isNull();
    }

    @Test
    void goodsReadOnlyRequestsApprovedGrPoHeadersInOneTenantBatchAndReferenceReadDoesNotCallBackInventory() {
        GrTransactionService goods = mock(GrTransactionService.class, CALLS_REAL_METHODS);
        GrHeaderRepo headers = mock(GrHeaderRepo.class);
        RefUsagePoService enrichment = mock(RefUsagePoService.class);
        MdPoCatalog catalog = mock(MdPoCatalog.class);
        ReflectionTestUtils.setField(goods, "grHeaderRepo", headers);
        ReflectionTestUtils.setField(goods, "refUsagePoService", enrichment);
        ReflectionTestUtils.setField(goods, "mdCatalog", catalog);
        ReflectionTestUtils.setField(goods, "entityReferenceResolver", mock(EntityReferenceResolver.class));
        ReflectionTestUtils.setField(goods, "sharedItemWarehouseAPI", mock(SharedItemWarehouseAPI.class));
        when(catalog.itemsWithExchangesByCodes(context, Set.of("ITEM"))).thenReturn(Map.of("ITEM", item));
        GrTransactionDTO approved = source(10L, "GR-1", "100", "KG");
        approved.setHeaderId(1L);
        GrTransactionDTO draft = source(11L, "GR-DRAFT", "100", "KG");
        draft.setHeaderId(2L);
        GrTransactionDTO returned = source(12L, "GI-RET", "100", "KG");
        returned.setHeaderId(3L);
        when(headers.findByCompanyIdAndIdIn(137L, Set.of(1L, 2L, 3L))).thenReturn(Stream.of(
                GrHeader.builder().id(1L).code("GR-1").status(1).transType("GR-PO").build(),
                GrHeader.builder().id(2L).code("GR-DRAFT").status(5).transType("GR-PO").build(),
                GrHeader.builder().id(3L).code("GI-RET").status(1).transType("GI-RET").build()));
        List<GrTransactionDTO> rows = List.of(approved, draft, returned);
        ReflectionTestUtils.invokeMethod(goods, "processBindData", context, rows, false);
        verify(headers, times(1)).findByCompanyIdAndIdIn(137L, Set.of(1L, 2L, 3L));
        verify(enrichment).enrichApprovedInventoryQuantities(context, rows, Map.of("ITEM", item), Set.of("GR-1"));
        clearInvocations(headers, enrichment);
        ReflectionTestUtils.invokeMethod(goods, "processBindData", context, rows, true);
        verifyNoInteractions(headers);
        verify(enrichment, never()).enrichApprovedInventoryQuantities(any(), any(), any(), any());
        clearInvocations(headers, enrichment);
        // Chọn GR để trả hàng chỉ bind dữ liệu cũ, không phát sinh phụ thuộc đọc tiến độ Kho.
        ReflectionTestUtils.invokeMethod(goods, "processBindData", context, rows, false, false);
        verifyNoInteractions(headers);
        verify(enrichment, never()).enrichApprovedInventoryQuantities(any(), any(), any(), any());
    }

    private void enrich(List<GrTransactionDTO> rows, Set<String> codes) {
        service.enrichApprovedInventoryQuantities(context, rows, Map.of("ITEM", item), codes);
    }

    private GrTransactionDTO source(Long id, String code, String quantity, String unit) {
        return GrTransactionDTO.builder().id(id).headerCode(code).itemId(20L).itemCode("ITEM")
                .quantity(new BigDecimal(quantity)).unit(unit).build();
    }

    private Line receipt(Long id, String unit, String quantity) {
        return new Line(id, unit, 1, new BigDecimal(quantity));
    }
}
