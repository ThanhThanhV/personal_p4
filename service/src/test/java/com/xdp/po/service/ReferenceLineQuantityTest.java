package com.xdp.po.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.integration.InvRefClient;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReferenceLineQuantityTest {

    private final RequestContext context = RequestContext.of(137L, "test");
    private final RefUsageRepo usages = mock(RefUsageRepo.class);
    private final SharedItemAPI itemApi = mock(SharedItemAPI.class);
    private final EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
    private final RefUsagePoService service = new RefUsagePoService(mock(InvRefClient.class), usages,
            mock(PrTransactionRepo.class), mock(PoTransactionRepo.class),
            mock(GrTransactionRepo.class), itemApi, resolver);

    @Test
    void motDongPoMuoiGrMotTramInvChiCongDungDongVaKhongNhanDoi() {
        List<RefUsage> grUsages = new ArrayList<>();
        List<RefUsage> invUsages = new ArrayList<>();
        List<GrTransactionDTO> grLines = new ArrayList<>();
        Set<String> grCodes = new HashSet<>();
        for (int grIndex = 0; grIndex < 10; grIndex++) {
            long grId = 100L + grIndex;
            String grCode = "GR-" + grIndex;
            grCodes.add(grCode);
            grUsages.add(usage("PO", "PO-1", 1L, "GR", grCode, grId, "10", "EA"));
            grLines.add(GrTransactionDTO.builder().id(grId).headerCode(grCode)
                    .quantity(BigDecimal.TEN).unit("EA").build());
            for (int invIndex = 0; invIndex < 10; invIndex++) {
                long invId = 1000L + grIndex * 10 + invIndex;
                invUsages.add(usage("GR", grCode, grId, "INV-GR", "INV-" + invId, invId, "1", "EA"));
            }
        }
        // Cung header nhung khac dong khong duoc lan vao PO dang xem.
        invUsages.add(usage("GR", "GR-0", 999L, "INV-GR", "INV-OTHER-LINE", 9999L, "500", "EA"));
        when(usages.findInventoryUsage(137L, "PO", Set.of("PO-1"), 1)).thenReturn(grUsages);
        when(usages.findInventoryUsage(137L, "GR", grCodes, 1)).thenReturn(invUsages);

        PoTransactionDTO po = poLine("EA");
        service.enrichPoTransactions(context, List.of(po), Map.of());
        service.enrichGrTransactions(context, grLines, Map.of());

        assertThat(po.getReferenceQuantity()).satisfies(quantity -> {
            assertThat(quantity.grQuantity()).isEqualByComparingTo("100");
            assertThat(quantity.invQuantity()).isEqualByComparingTo("100");
            assertThat(quantity.grCodes()).hasSize(10);
            assertThat(quantity.invCodes()).hasSize(100);
        });
        assertThat(grLines).allSatisfy(line -> {
            assertThat(line.getReferenceQuantity().invQuantity()).isEqualByComparingTo("10");
            assertThat(line.getReferenceQuantity().invCodes()).hasSize(10);
            assertThat(line.getReferenceQuantity().grQuantity()).isZero();
        });
        verify(usages).findInventoryUsage(137L, "PO", Set.of("PO-1"), 1);
        verify(usages, times(2)).findInventoryUsage(137L, "GR", grCodes, 1);
        verifyNoMoreInteractions(usages);
        verifyNoInteractions(itemApi, resolver);
    }

    @Test
    void quyDoiVeDonViDongPoVaGrTuNhieuNhomDonViUsage() {
        ItemDTO item = item();
        RefUsage gr = usage("PO", "PO-1", 1L, "GR", "GR-1", 10L, "20", "PACK");
        List<RefUsage> inv = List.of(
                usage("GR", "GR-1", 10L, "INV-GR", "INV-1", 100L, "30", "EA"),
                usage("GR", "GR-1", 10L, "INV-GR", "INV-2", 101L, "14", "PACK"),
                usage("GR", "GR-WRONG", 10L, "INV-GR", "INV-WRONG", 102L, "100", "EA"));
        when(usages.findInventoryUsage(137L, "PO", Set.of("PO-1"), 1)).thenReturn(List.of(gr));
        when(usages.findInventoryUsage(137L, "GR", Set.of("GR-1"), 1)).thenReturn(inv);
        PoTransactionDTO po = poLine("BOX");
        po.setQuantity(BigDecimal.TEN);
        po.setRate(BigDecimal.ONE);
        service.enrichPoTransactions(context, List.of(po), Map.of("ITEM-1", item));
        assertThat(po.getRate()).isEqualByComparingTo("10");
        assertThat(po.getBaseQuantity()).isEqualByComparingTo("100");
        assertThat(po.getReferenceQuantity()).satisfies(quantity -> {
            assertThat(quantity.unit()).isEqualTo("BOX");
            assertThat(quantity.baseUnit()).isEqualTo("EA");
            assertThat(quantity.grQuantity()).isEqualByComparingTo("10");
            assertThat(quantity.invQuantity()).isEqualByComparingTo("10");
            assertThat(quantity.grBaseQuantity()).isEqualByComparingTo("100");
            assertThat(quantity.invBaseQuantity()).isEqualByComparingTo("100");
            assertThat(quantity.invCodes()).containsExactlyInAnyOrder("INV-1", "INV-2");
        });

        GrTransactionDTO grLine = GrTransactionDTO.builder().id(10L).headerCode("GR-1")
                .itemId(7L).unit("PACK").unitBase("EA").quantity(new BigDecimal("20")).build();
        service.enrichGrTransactions(context, List.of(grLine), Map.of("ITEM-1", item));
        assertThat(grLine.getReferenceQuantity().invQuantity()).isEqualByComparingTo("20");
        assertThat(grLine.getReferenceQuantity().invBaseQuantity()).isEqualByComparingTo("100");
        verifyNoInteractions(itemApi, resolver);
    }

    @Test
    void chiLamTronSauKhiCongKhongCanCauHinhChieuQuyDoiNguoc() {
        ItemDTO item = ItemDTO.builder().id(7L).unit("EA").exchanges(List.of(
                ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(new BigDecimal("3")).build()
        )).build();
        List<RefUsage> inv = new ArrayList<>();
        for (long id = 1; id <= 3; id++) {
            inv.add(usage("GR", "GR-1", 10L, "INV-GR", "INV-" + id, id, "1", "EA"));
        }
        when(usages.findInventoryUsage(137L, "GR", Set.of("GR-1"), 1)).thenReturn(inv);
        GrTransactionDTO gr = GrTransactionDTO.builder().id(10L).headerCode("GR-1")
                .itemId(7L).unit("BOX").quantity(BigDecimal.ONE).build();
        service.enrichGrTransactions(context, List.of(gr), Map.of("ITEM-1", item));
        assertThat(gr.getReferenceQuantity().invQuantity()).isEqualByComparingTo("1");
        assertThat(gr.getReferenceQuantity().invBaseQuantity()).isEqualByComparingTo("3");
    }

    @Test
    void thieuQuyDoiTraLoiKhongMacDinhTyLeMot() {
        when(usages.findInventoryUsage(137L, "PO", Set.of("PO-1"), 1)).thenReturn(List.of(
                usage("PO", "PO-1", 1L, "GR", "GR-1", 10L, "100", "EA")));
        ItemDTO item = ItemDTO.builder().id(7L).code("ITEM-1").unit("EA").build();
        assertThatThrownBy(() -> service.enrichPoTransactions(context, List.of(poLine("BOX")), Map.of("ITEM-1", item)))
                .isInstanceOfSatisfying(BusinessException.class, error ->
                        assertThat(error.getCode()).isEqualTo(ValidationCode.ref_usage_validate_not_found_item_exchange_detail.getCode()));
    }

    @Test
    void chuaCoUsageTraObjectZeroVaKhongGoiDichVuThem() {
        PoTransactionDTO po = poLine("BOX");
        service.enrichPoTransactions(context, List.of(po), Map.of("ITEM-1", item()));
        assertThat(po.getReferenceQuantity()).satisfies(quantity -> {
            assertThat(quantity.unit()).isEqualTo("BOX");
            assertThat(quantity.baseUnit()).isEqualTo("EA");
            assertThat(quantity.grQuantity()).isZero();
            assertThat(quantity.invQuantity()).isZero();
            assertThat(quantity.grBaseQuantity()).isZero();
            assertThat(quantity.invBaseQuantity()).isZero();
            assertThat(quantity.grCodes()).isEmpty();
            assertThat(quantity.invCodes()).isEmpty();
        });
        verifyNoInteractions(itemApi, resolver);
    }

    @Test
    void jsonServiceSdkLaObjectConHeaderVanLaMang() throws Exception {
        ReferenceQuantityDTO quantity = new ReferenceQuantityDTO(1L, "BOX", "EA",
                BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("100"), new BigDecimal("100"),
                Set.of("GR-1"), Set.of("INV-1"));
        PoTransactionDTO po = poLine("BOX");
        po.setReferenceQuantity(quantity);
        GrTransactionDTO gr = GrTransactionDTO.builder().id(1L).referenceQuantity(quantity).build();
        ObjectMapper mapper = new ObjectMapper();
        for (Object row : List.of(po, gr,
                com.xdp.scm_po.sdk.dto.PoTransactionDTO.builder().id(1L).referenceQuantity(quantity).build(),
                com.xdp.scm_po.sdk.dto.GrTransactionDTO.builder().id(1L).referenceQuantity(quantity).build())) {
            JsonNode json = mapper.valueToTree(row);
            assertThat(json.has("referenceQuantities")).isFalse();
            assertThat(json.path("referenceQuantity").isObject()).isTrue();
            ReferenceQuantityDTO decoded = mapper.treeToValue(json.get("referenceQuantity"), ReferenceQuantityDTO.class);
            assertThat(decoded).usingRecursiveComparison()
                    .withComparatorForType(BigDecimal::compareTo, BigDecimal.class).isEqualTo(quantity);
        }
        JsonNode header = mapper.valueToTree(PoHeaderDTO.builder().referenceQuantities(List.of(quantity)).build());
        assertThat(header.path("referenceQuantities").isArray()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"KG", "kg", " kg "})
    void tanVaKgTraHaiDonViTheoDungDongNguon(String baseUnit) {
        ItemDTO item = ItemDTO.builder().id(7L).code("ITEM-1").unit(baseUnit).exchanges(List.of(
                ItemExchangeDTO.builder().fromUnit("TAN").toUnit("KG")
                        .rate(new BigDecimal("1000")).build())).build();
        RefUsage firstGr = usage("PO", "PO-1", 1L, "GR", "GR-TAN", 10L, "1000", "KG");
        // Quantity la TAN nhung baseQuantity da la KG, khong nhan ty le lan nua.
        firstGr.setQuantity(BigDecimal.ONE);
        firstGr.setUnit("TAN");
        when(usages.findInventoryUsage(137L, "PO", Set.of("PO-1"), 1)).thenReturn(List.of(
                firstGr, usage("PO", "PO-1", 1L, "GR", "GR-KG", 11L, "500", "KG")));
        List<RefUsage> inv = List.of(
                usage("GR", "GR-TAN", 10L, "INV-GR", "INV-1", 100L, "250", "KG"),
                usage("GR", "GR-TAN", 10L, "INV-GR", "INV-2", 101L, "250", "KG"),
                usage("GR", "GR-KG", 11L, "INV-GR", "INV-3", 102L, "250", "KG"));
        when(usages.findInventoryUsage(137L, "GR", Set.of("GR-TAN", "GR-KG"), 1)).thenReturn(inv);
        PoTransactionDTO po = poLine("TAN");
        po.setQuantity(new BigDecimal("2"));
        GrTransactionDTO grTan = GrTransactionDTO.builder().id(10L).headerCode("GR-TAN")
                .itemId(7L).unit("TAN").quantity(BigDecimal.ONE).build();
        GrTransactionDTO grKg = GrTransactionDTO.builder().id(11L).headerCode("GR-KG")
                .itemId(7L).unit("KG").quantity(new BigDecimal("500")).build();

        service.enrichPoTransactions(context, List.of(po), Map.of("ITEM-1", item));
        service.enrichGrTransactions(context, List.of(grTan, grKg), Map.of("ITEM-1", item));

        assertThat(po.getReferenceQuantity()).satisfies(quantity -> {
            assertThat(quantity.unit()).isEqualTo("TAN");
            assertThat(quantity.baseUnit()).isEqualTo("KG");
            assertThat(quantity.grQuantity()).isEqualByComparingTo("1.5");
            assertThat(quantity.invQuantity()).isEqualByComparingTo("0.75");
            assertThat(quantity.grBaseQuantity()).isEqualByComparingTo("1500");
            assertThat(quantity.invBaseQuantity()).isEqualByComparingTo("750");
        });
        assertThat(po.getRate()).isEqualByComparingTo("1000");
        assertThat(po.getBaseQuantity()).isEqualByComparingTo("2000");
        assertThat(grTan.getReferenceQuantity().invQuantity()).isEqualByComparingTo("0.5");
        assertThat(grTan.getReferenceQuantity().invBaseQuantity()).isEqualByComparingTo("500");
        assertThat(grKg.getReferenceQuantity().invQuantity()).isEqualByComparingTo("250");
        assertThat(grKg.getReferenceQuantity().invBaseQuantity()).isEqualByComparingTo("250");
        assertThat(grKg.getRate()).isEqualByComparingTo("1");
        verifyNoInteractions(itemApi, resolver);
    }

    @Test
    void tanChuaCoUsageVanCoHaiDonViVaTyLeDung() {
        ItemDTO item = ItemDTO.builder().id(7L).unit("KG").exchanges(List.of(
                ItemExchangeDTO.builder().fromUnit("TAN").toUnit("KG")
                        .rate(new BigDecimal("1000")).build())).build();
        PoTransactionDTO po = poLine("TAN");
        po.setQuantity(new BigDecimal("2"));
        service.enrichPoTransactions(context, List.of(po), Map.of("ITEM-1", item));
        assertThat(po.getReferenceQuantity().unit()).isEqualTo("TAN");
        assertThat(po.getReferenceQuantity().baseUnit()).isEqualTo("KG");
        assertThat(po.getReferenceQuantity().grQuantity()).isZero();
        assertThat(po.getReferenceQuantity().invQuantity()).isZero();
        assertThat(po.getReferenceQuantity().grBaseQuantity()).isZero();
        assertThat(po.getReferenceQuantity().invBaseQuantity()).isZero();
        assertThat(po.getBaseQuantity()).isEqualByComparingTo("2000");
    }

    private PoTransactionDTO poLine(String unit) {
        return PoTransactionDTO.builder().id(1L).headerCode("PO-1").itemId(7L)
                .unit(unit).quantity(new BigDecimal("100")).build();
    }

    private ItemDTO item() {
        return ItemDTO.builder().id(7L).code("ITEM-1").unit("EA").exchanges(List.of(
                ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(BigDecimal.TEN).build(),
                ItemExchangeDTO.builder().fromUnit("PACK").toUnit("EA").rate(new BigDecimal("5")).build()
        )).build();
    }

    private RefUsage usage(String sourceType, String sourceCode, Long sourceId,
                           String targetType, String targetCode, Long targetId, String amount, String unit) {
        return RefUsage.builder().companyId(137L).sourceType(sourceType).sourceCode(sourceCode).sourceTransId(sourceId)
                .targetType(targetType).targetCode(targetCode).targetTransId(targetId)
                .quantity(new BigDecimal(amount)).unit(unit).baseQuantity(new BigDecimal(amount))
                .baseUnit(unit).status(1).build();
    }
}
