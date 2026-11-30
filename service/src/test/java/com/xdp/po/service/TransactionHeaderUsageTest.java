package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionHeaderUsageTest {
    @Mock PoTransactionRepo poTransactionRepo;
    @Mock GrTransactionRepo grTransactionRepo;
    @Mock GrHeaderRepo grHeaderRepo;
    @Mock GrHeaderService grHeaderService;
    @Mock EntityReferenceResolver entityReferenceResolver;
    @Mock SharedItemAPI sharedItemAPI;
    @Mock SharedItemWarehouseAPI sharedItemWarehouseAPI;
    @Mock RefUsagePoService refUsagePoService;
    @InjectMocks PoTransactionService poService;
    @InjectMocks GrTransactionService grService;
    final RequestContext context = RequestContext.of(137L, "test");

    @Test
    void poHeaderIdVaHeaderCodeTraUsageTheoDong() {
        PoTransactionProjection projection = mock(PoTransactionProjection.class);
        when(projection.getId()).thenReturn(1L);
        when(projection.getHeaderCode()).thenReturn("PO-1");
        when(projection.getQuantity()).thenReturn(BigDecimal.TEN);
        when(poTransactionRepo.findByHeaderId(137L, 100L)).thenReturn(Stream.of(projection));
        // Tenant core khong co extData; chi kiem tra response duong header.
        com.xdp.po.factory.PoTransactionExtensionFactory extFactory = mock(com.xdp.po.factory.PoTransactionExtensionFactory.class, RETURNS_DEEP_STUBS);
        when(extFactory.get(137L).loadExtraFields(context, 1L)).thenReturn(java.util.Map.of());
        ReflectionTestUtils.setField(poService, "poTransactionExtensionFactory", extFactory);
        doAnswer(call -> {
            List<PoTransactionDTO> lines = call.getArgument(1);
            lines.forEach(t -> t.setReferenceQuantity(progress(t.getId())));
            return null;
        }).when(refUsagePoService).enrichPoTransactions(eq(context), anyList(), anyMap());
        assertUsage(poService.getByHeaderId(context, 100L).getFirst().getReferenceQuantity());
        PoTransactionDTO line = PoTransactionDTO.builder().id(1L).headerCode("PO-1").quantity(BigDecimal.TEN).build();
        when(poTransactionRepo.getPoTransactionBy(137L, "PO-1", -1)).thenReturn(Stream.of(line));
        assertUsage(poService.getByHeaderCode(context, "PO-1").getFirst().getReferenceQuantity());
        verify(refUsagePoService, times(2)).enrichPoTransactions(eq(context), anyList(), anyMap());
    }

    @Test
    void grHeaderIdVaHeaderCodeTraUsageTheoDong() {
        when(grHeaderService.getById(context, 100L)).thenReturn(GrHeaderDTO.builder().transType("GR").build());
        GrTransactionProjection projection = mock(GrTransactionProjection.class);
        when(projection.getId()).thenReturn(10L);
        when(projection.getHeaderCode()).thenReturn("GR-1");
        when(grTransactionRepo.findByHeaderId(137L, 100L)).thenReturn(Stream.of(projection));
        doAnswer(call -> {
            List<GrTransactionDTO> lines = call.getArgument(1);
            lines.forEach(t -> t.setReferenceQuantity(progress(t.getId())));
            return null;
        }).when(refUsagePoService).enrichGrTransactions(eq(context), anyList(), anyMap());
        assertUsage(grService.getByHeaderId(context, 100L).getFirst().getReferenceQuantity());
        when(grTransactionRepo.getGrTransactionDTOsBy(137L, "GR-1", -1)).thenReturn(Stream.of(
                GrTransactionDTO.builder().id(10L).headerCode("GR-1").build()));
        assertUsage(grService.getByHeaderCode(context, "GR-1").getFirst().getReferenceQuantity());
        verify(refUsagePoService, times(2)).enrichGrTransactions(eq(context), anyList(), anyMap());
    }

    private ReferenceQuantityDTO progress(Long id) {
        return new ReferenceQuantityDTO(id, "EA", BigDecimal.TEN, new BigDecimal("9"), Set.of("GR-1"), Set.of("INV-1"));
    }

    private void assertUsage(ReferenceQuantityDTO quantity) {
        assertThat(quantity.invQuantity()).isEqualByComparingTo("9");
    }
}
