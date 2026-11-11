package com.xdp.po.service;

import com.xdp.po.integration.InvRefClient;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.*;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrInventoryUsageTest {
    final RequestContext context = RequestContext.of(137L, "test");
    final RefUsageRepo usageRepo = mock(RefUsageRepo.class);
    final GrTransactionRepo grRepo = mock(GrTransactionRepo.class);
    final MdPoCatalog itemApi = mock(MdPoCatalog.class);
    final RefUsagePoService service = new RefUsagePoService(mock(InvRefClient.class), usageRepo, mock(PrTransactionRepo.class),
            mock(PoTransactionRepo.class), grRepo, itemApi, mock(EntityReferenceResolver.class));
    final GrTransaction source = GrTransaction.builder().id(10L).headerCode("GR-1").itemId(20L)
            .quantity(new BigDecimal("10")).unit("EA").status(1).build();

    @BeforeEach void fixtures() {
        when(grRepo.findByCompanyIdAndIdIn(eq(137L), anySet())).thenAnswer(i -> Stream.of(source));
        when(grRepo.inventoryLines(eq(137L), anySet(), eq(1))).thenReturn(List.of(source));
        when(itemApi.itemsByIds(eq(context), anySet())).thenReturn(Map.of(20L, ItemDTO.builder().id(20L).unit("EA").build()));
        when(itemApi.itemsWithExchangesByIds(eq(context), anySet())).thenReturn(Map.of(20L, ItemDTO.builder().id(20L).unit("EA").build()));
        when(usageRepo.findExistingUsageKeys(eq(137L), anySet())).thenAnswer(i -> Stream.empty());
        when(usageRepo.findByUsedSources(eq(137L), anySet(), eq(1))).thenAnswer(i -> Stream.empty());
    }

    @Test void nhapKiemTraKhongGhiUsageVaKhoaNguon() {
        service.validateInventoryUsage(context, List.of(request(100L, "9")));
        verify(grRepo).lockInventorySources(137L, Set.of(10L));
        verify(usageRepo, never()).saveAll(any());
    }

    @Test void ghiLapVaSuaChinhPhieuTuMuoiXuongChinLenMuoiKhongCongTrung() {
        RefUsage stored = stored("10");
        when(usageRepo.findExistingUsageKeys(eq(137L), anySet())).thenAnswer(i -> Stream.of(stored));
        when(usageRepo.findByUsedSources(eq(137L), anySet(), eq(1))).thenAnswer(i -> Stream.of(stored));
        service.processSave(context, List.of(request(100L, "10")));
        service.processSave(context, List.of(request(100L, "9")));
        service.processSave(context, List.of(request(100L, "10")));
        assertThat(stored.getBaseQuantity()).isEqualByComparingTo("10");
        assertThatThrownBy(() -> service.processSave(context, List.of(request(100L, "11"))))
                .isInstanceOf(BusinessException.class);
    }

    @Test void nhieuDongCungNguonCongTruocCheckVaPhieuKhacDaDungChanVuot() {
        assertThatThrownBy(() -> service.processSave(context, List.of(request(100L, "6"), request(101L, "5"))))
                .isInstanceOf(BusinessException.class);
        when(usageRepo.findByUsedSources(eq(137L), anySet(), eq(1))).thenAnswer(i -> Stream.of(stored("9")));
        assertThatThrownBy(() -> service.processSave(context, List.of(request(101L, "2"))))
                .isInstanceOf(BusinessException.class);
        service.processSave(context, List.of(request(101L, "1")));
    }

    @Test void goLapVaKeoLaiKhongHuyGRKhongPO() {
        RefUsage stored = stored("9");
        when(usageRepo.findExistingUsageKeys(eq(137L), anySet())).thenAnswer(i -> Stream.of(stored));
        service.releaseInventoryUsage(context, List.of(request(100L, "9")));
        service.releaseInventoryUsage(context, List.of(request(100L, "9")));
        assertThat(stored.getStatus()).isZero();
        service.processSave(context, List.of(request(100L, "10")));
        assertThat(stored.getStatus()).isEqualTo(1);
        assertThat(stored.getBaseQuantity()).isEqualByComparingTo("10");
        verify(grRepo, never()).save(any());
    }

    @Test void chanNguonKhongDuyetItemSaiMaHeaderSaiVaSoAm() {
        when(grRepo.inventoryLines(eq(137L), anySet(), eq(1))).thenReturn(List.of());
        assertThatThrownBy(() -> service.processSave(context, List.of(request(100L, "1")))).isInstanceOf(BusinessException.class);
        when(grRepo.inventoryLines(eq(137L), anySet(), eq(1))).thenReturn(List.of(source));
        RefUsagePoDTO wrongCode = request(100L, "1");
        wrongCode.setSourceCode("GR-OTHER");
        assertThatThrownBy(() -> service.processSave(context, List.of(wrongCode))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.processSave(context, List.of(request(100L, "-1")))).isInstanceOf(BusinessException.class);
    }

    @Test void poGomINVQuaDongGRKhongNhanDoiVaKhongCongKhacDonVi() {
        RefUsage po = RefUsage.builder().sourceType("PO").sourceCode("PO-1").sourceTransId(1L)
                .targetType("GR").targetCode("GR-1").targetTransId(10L).baseQuantity(new BigDecimal("10")).baseUnit("EA").build();
        RefUsage one = stored("4");
        RefUsage two = stored("5");
        two.setTargetCode("INV-2");
        when(usageRepo.findInventoryUsage(137L, "PO", Set.of("PO-1"), 1)).thenReturn(List.of(po));
        when(usageRepo.findInventoryUsage(137L, "GR", Set.of("GR-1"), 1)).thenReturn(List.of(one, two));
        PoHeaderDTO header = PoHeaderDTO.builder().code("PO-1").build();
        service.enrichPoHeaders(context, List.of(header));
        assertThat(header.getReferenceQuantities()).singleElement().satisfies(q -> {
            assertThat(q.grQuantity()).isEqualByComparingTo("10");
            assertThat(q.invQuantity()).isEqualByComparingTo("9");
            assertThat(q.invCodes()).containsExactlyInAnyOrder("INV-1", "INV-2");
        });
    }

    @Test void transactionGomDungDongPOVaGRKhongLayUsageDongKhac() {
        RefUsage po = RefUsage.builder().sourceType("PO").sourceCode("PO-1").sourceTransId(1L)
                .targetType("GR").targetCode("GR-1").targetTransId(10L)
                .baseQuantity(BigDecimal.TEN).baseUnit("EA").build();
        RefUsage otherPo = RefUsage.builder().sourceType("PO").sourceCode("PO-1").sourceTransId(2L)
                .targetType("GR").targetCode("GR-2").targetTransId(11L)
                .baseQuantity(new BigDecimal("20")).baseUnit("EA").build();
        RefUsage inv = stored("9");
        when(usageRepo.findInventoryUsage(137L, "PO", Set.of("PO-1"), 1)).thenReturn(List.of(po, otherPo));
        when(usageRepo.findInventoryUsage(137L, "GR", Set.of("GR-1", "GR-2"), 1)).thenReturn(List.of(inv));
        PoTransactionDTO poLine = PoTransactionDTO.builder().id(1L).headerCode("PO-1").unit("EA").build();
        PoTransactionDTO emptyLine = PoTransactionDTO.builder().id(3L).headerCode("PO-1").unit("EA").build();
        service.enrichPoTransactions(context, List.of(poLine, emptyLine), Map.of());
        assertThat(poLine.getReferenceQuantity()).satisfies(q -> {
            assertThat(q.grQuantity()).isEqualByComparingTo("10");
            assertThat(q.invQuantity()).isEqualByComparingTo("9");
            assertThat(q.sourceTransId()).isEqualTo(1L);
        });
        assertThat(emptyLine.getReferenceQuantity().grQuantity()).isZero();
        assertThat(emptyLine.getReferenceQuantity().invQuantity()).isZero();
        assertThat(emptyLine.getReferenceQuantity().unit()).isEqualTo("EA");
        when(usageRepo.findInventoryUsage(137L, "GR", Set.of("GR-1"), 1)).thenReturn(List.of(inv));
        com.xdp.po.dto.GrTransactionDTO grLine = com.xdp.po.dto.GrTransactionDTO.builder()
                .id(10L).headerCode("GR-1").unit("EA").build();
        service.enrichGrTransactions(context, List.of(grLine), Map.of());
        assertThat(grLine.getReferenceQuantity()).satisfies(q -> {
            assertThat(q.invQuantity()).isEqualByComparingTo("9");
            assertThat(q.invCodes()).containsExactly("INV-1");
        });
        verify(usageRepo, times(1)).findInventoryUsage(137L, "PO", Set.of("PO-1"), 1);
    }

    RefUsagePoDTO request(Long targetId, String quantity) {
        return RefUsagePoDTO.builder().sourceType("GR").sourceCode("GR-1").sourceTransId(10L)
                .targetType("INV-GR").targetCode("INV-1").targetTransId(targetId).targetItemId(20L)
                .quantity(new BigDecimal(quantity)).unit("EA").build();
    }

    RefUsage stored(String quantity) {
        return RefUsage.builder().sourceType("GR").sourceCode("GR-1").sourceTransId(10L)
                .targetType("INV-GR").targetCode("INV-1").targetTransId(100L)
                .quantity(new BigDecimal(quantity)).baseQuantity(new BigDecimal(quantity)).baseUnit("EA").unit("EA").status(1).build();
    }
}
