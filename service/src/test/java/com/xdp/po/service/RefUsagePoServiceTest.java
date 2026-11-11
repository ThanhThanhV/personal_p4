package com.xdp.po.service;

import com.xdp.po.integration.InvRefClient;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.*;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

import static org.assertj.core.api.Assertions.assertThat;

class RefUsagePoServiceTest {

        @Test
        void normalizeNullableTextRemovesEmbeddedNullBytes() {
                assertThat(RefUsagePoService.normalizeNullableText("PO\0-001\0"))
                                .isEqualTo("PO-001");
        }

        @Test
        void normalizeNullableTextKeepsNullAndCleanValues() {
                assertThat(RefUsagePoService.normalizeNullableText(null)).isNull();
                assertThat(RefUsagePoService.normalizeNullableText("PO-001"))
                                .isEqualTo("PO-001");
        }

        @Test
        void normalizeNullableTextConvertsEmptyValuesToNull() {
                assertThat(RefUsagePoService.normalizeNullableText("")).isNull();
                assertThat(RefUsagePoService.normalizeNullableText("   ")).isNull();
                assertThat(RefUsagePoService.normalizeNullableText("\0\0")).isNull();
        }

        @Test
        void toVisibleLogValueEscapesControlCharacters() {
                assertThat(RefUsagePoService.toVisibleLogValue("PO\0-001\n"))
                                .isEqualTo("\"PO\\u0000-001\\u000A\"");
                assertThat(RefUsagePoService.toVisibleLogValue(null))
                                .isEqualTo("<null>");
        }

        @Test
        void convertToBaseQuantityReturnsQuantityWhenUnitIsAlreadyBase() {
                ItemDTO item = ItemDTO.builder().unit("A").build();

                assertThat(RefUsagePoService.convertToBaseQuantity(
                                item, "A", new BigDecimal("12.5"), "A")).isEqualByComparingTo("12.5");
        }

        @Test
        void applyPoReqGrRemainingComparesDifferentUnitsThroughBaseAndRepairsLegacyUsage() {
                RefUsageRepo refUsageRepo = mock(RefUsageRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                RefUsagePoService service = new RefUsagePoService(mock(InvRefClient.class),
                                refUsageRepo,
                                mock(PrTransactionRepo.class),
                                mock(PoTransactionRepo.class),
                                mock(GrTransactionRepo.class),
                                sharedItemAPI,
                                mock(EntityReferenceResolver.class));
                ItemDTO item = ItemDTO.builder()
                                .id(10L)
                                .unit("A")
                                .exchanges(List.of(
                                                ItemExchangeDTO.builder().fromUnit("B").toUnit("A")
                                                                .rate(new BigDecimal("10")).build(),
                                                ItemExchangeDTO.builder().fromUnit("C").toUnit("A")
                                                                .rate(new BigDecimal("2")).build()))
                                .build();
                PoTransactionDTO poLine = PoTransactionDTO.builder()
                                .id(100L).itemId(10L).unit("B").quantity(new BigDecimal("10"))
                                .build();
                RefUsage legacyUsage = RefUsage.builder()
                                .sourceType("PO").sourceCode("PO-001").sourceTransId(100L)
                                .targetType("REQ-GR").targetCode("REQ-GR-001").targetTransId(200L)
                                .unit("C").quantity(new BigDecimal("50"))
                                .baseUnit("A").baseQuantity(BigDecimal.ZERO)
                                .status(1)
                                .build();
                RequestContext context = RequestContext.of(1L, "tester");

                when(sharedItemAPI.itemsWithExchangesByIds(context, Set.of(10L))).thenReturn(Map.of(10L, item));
                when(refUsageRepo.findActivePoReqGrUsages(1L, Set.of(100L))).thenReturn(List.of(legacyUsage));

                Set<Long> remaining = service.applyPoReqGrRemaining(context, List.of(poLine));

                assertThat(remaining).isEmpty();
                assertThat(poLine.getBaseQuantity()).isEqualByComparingTo("100");
                assertThat(poLine.getRemainQtyAtTime()).isEqualByComparingTo("0");
                assertThat(legacyUsage.getBaseQuantity()).isEqualByComparingTo("100");
                verify(refUsageRepo).saveAll(anyList());
        }

        @Test
        void convertToBaseQuantityRejectsMissingExchangeInsteadOfReturningZero() {
                ItemDTO item = ItemDTO.builder()
                                .id(10L).code("ITEM-001").name("Thép cuộn")
                                .unit("A").exchanges(List.of())
                                .build();

                assertThatThrownBy(() -> RefUsagePoService.convertToBaseQuantity(
                                item, "C", BigDecimal.TEN, "A"))
                                .isInstanceOfSatisfying(BusinessException.class, exception -> {
                                        assertThat(exception.getMessage())
                                                        .isEqualTo("ref_usage.validate.not_found.item_exchange_detail");
                                        assertThat(exception.getArgs())
                                                        .containsExactly(RefUsagePoService.describeItem(item), "C",
                                                                        "A");
                                });
                assertThat(RefUsagePoService.describeItem(item))
                                .isEqualTo("ITEM-001 - Thép cuộn (ID: 10)");
        }

        @Test
        void applyPoReqGrRemainingReportsTheMissingItemId() {
                RefUsageRepo refUsageRepo = mock(RefUsageRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                RefUsagePoService service = new RefUsagePoService(mock(InvRefClient.class),
                                refUsageRepo,
                                mock(PrTransactionRepo.class),
                                mock(PoTransactionRepo.class),
                                mock(GrTransactionRepo.class),
                                sharedItemAPI,
                                mock(EntityReferenceResolver.class));
                RequestContext context = RequestContext.of(1L, "tester");
                PoTransactionDTO poLine = PoTransactionDTO.builder()
                                .id(100L).itemId(999L).unit("A").quantity(BigDecimal.TEN)
                                .build();
                when(sharedItemAPI.itemsWithExchangesByIds(context, Set.of(999L))).thenReturn(Map.of());
                when(refUsageRepo.findActivePoReqGrUsages(1L, Set.of(100L))).thenReturn(List.of());

                assertThatThrownBy(() -> service.applyPoReqGrRemaining(context, List.of(poLine)))
                                .isInstanceOf(BusinessException.class)
                                .hasMessage("ref_usage.validate.not_found.item_with_id");
        }

        @Test
        void processCancelRepairsLegacyBaseBeforeSubtracting() {
                RefUsageRepo refUsageRepo = mock(RefUsageRepo.class);
                PoTransactionRepo poTransactionRepo = mock(PoTransactionRepo.class);
                MdPoCatalog sharedItemAPI = mock(MdPoCatalog.class);
                RefUsagePoService service = new RefUsagePoService(mock(InvRefClient.class),
                                refUsageRepo,
                                mock(PrTransactionRepo.class),
                                poTransactionRepo,
                                mock(GrTransactionRepo.class),
                                sharedItemAPI,
                                mock(EntityReferenceResolver.class));
                ItemDTO item = ItemDTO.builder()
                                .id(10L).unit("A")
                                .exchanges(List.of(
                                                ItemExchangeDTO.builder().fromUnit("B").toUnit("A")
                                                                .rate(new BigDecimal("10")).build(),
                                                ItemExchangeDTO.builder().fromUnit("C").toUnit("A")
                                                                .rate(new BigDecimal("2")).build()))
                                .build();
                PoTransaction source = PoTransaction.builder()
                                .id(100L).headerCode("PO-001").itemId(10L)
                                .unit("B").quantity(new BigDecimal("10"))
                                .build();
                RefUsage usage = RefUsage.builder()
                                .sourceType("PO").sourceCode("PO-001").sourceTransId(100L)
                                .targetType("REQ-GR").targetCode("REQ-GR-001").targetTransId(200L)
                                .unit("C").quantity(new BigDecimal("50"))
                                .baseUnit("A").baseQuantity(BigDecimal.ZERO)
                                .status(1)
                                .build();
                RefUsagePoDTO cancel = RefUsagePoDTO.builder()
                                .sourceType("PO").sourceCode("PO-001").sourceTransId(100L)
                                .targetType("REQ-GR").targetCode("REQ-GR-001").targetTransId(200L)
                                .targetItemId(10L).unit("C").quantity(new BigDecimal("50"))
                                .build();
                RequestContext context = RequestContext.of(1L, "tester");

                when(poTransactionRepo.findByCompanyIdAndIdIn(1L, Set.of(100L)))
                                .thenReturn(java.util.stream.Stream.of(source));
                when(sharedItemAPI.itemsWithExchangesByIds(context, Set.of(10L))).thenReturn(Map.of(10L, item));
                when(refUsageRepo.findByUsedSources(1L, Set.of(cancel.buildUsedSourceKey()), 1))
                                .thenReturn(java.util.stream.Stream.of(usage));

                service.processCancel(context, List.of(cancel));

                assertThat(usage.getBaseQuantity()).isEqualByComparingTo("0");
                assertThat(usage.getQuantity()).isEqualByComparingTo("0");
                assertThat(usage.getStatus()).isZero();
                verify(refUsageRepo).saveAll(any());
        }
}
