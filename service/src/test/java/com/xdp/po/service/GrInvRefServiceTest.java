package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.repository.custom.GrInvRefRepo.UnitKey;
import com.xdp.po.repository.custom.GrInvRefRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_po.sdk.dto.GrInvLineDTO;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Kiem tra quy doi/batch qua API master; khong dung database hay HTTP runtime. */
class GrInvRefServiceTest {

    private final RequestContext context = RequestContext.of(137L, "tester");
    private final GrInvRefRepo repo = mock(GrInvRefRepo.class);
    private final MdPoCatalog items = mock(MdPoCatalog.class);
    private final GrInvRefService service = new GrInvRefService(
            repo, items, mock(EntityReferenceResolver.class));
    private final GrInvRefSearch search = new GrInvRefSearch();
    private final PageRequest page = PageRequest.of(0, 20);

    @Test
    void motDonViKhongCanGoiMasterVaKhongLamMatTrangRong() {
        Map<UnitKey, BigDecimal> rates = Map.of(new UnitKey(20L, "TEP"), BigDecimal.ONE);
        when(repo.units(137L, search)).thenReturn(rates.keySet());
        when(repo.headers(137L, search, rates, page)).thenReturn(Page.empty(page));
        assertThat(service.refs(context, search, page)).isEmpty();
        verify(repo).headers(137L, search, rates, page);
        verifyNoInteractions(items);
    }

    @Test
    void nhieuDonViDungCungHeSoBaseKhongLamTron() {
        when(repo.units(137L, search)).thenReturn(Set.of(new UnitKey(20L, "BOX"), new UnitKey(20L, "EA")));
        BigDecimal rate = new BigDecimal("0.000000000000001");
        when(items.itemsWithExchangesByIds(context, Set.of(20L))).thenReturn(Map.of(20L, item(20L, rate)));
        when(repo.headers(eq(137L), eq(search), anyMap(), eq(page))).thenReturn(Page.empty(page));
        service.refs(context, search, page);
        verify(repo).headers(137L, search,
                Map.of(new UnitKey(20L, "EA"), BigDecimal.ONE, new UnitKey(20L, "BOX"), rate), page);
    }

    @Test
    void thieuItemHoacQuyDoiPhaiBaoLoiKhongMacDinhHeSoMot() {
        when(repo.units(137L, search)).thenReturn(Set.of(new UnitKey(20L, "BOX"), new UnitKey(20L, "EA")));
        when(items.itemsWithExchangesByIds(context, Set.of(20L))).thenReturn(Map.of());
        assertThatThrownBy(() -> service.refs(context, search, page)).isInstanceOf(BusinessException.class);
        when(items.itemsWithExchangesByIds(context, Set.of(20L))).thenReturn(Map.of(20L,
                ItemDTO.builder().id(20L).unit("EA").exchanges(List.of()).build()));
        assertThatThrownBy(() -> service.refs(context, search, page)).isInstanceOf(BusinessException.class);
        verify(repo, never()).headers(any(), any(), anyMap(), any());
    }

    @Test
    void masterDuocGoiTheoBatchToiDaHaiTram() {
        Set<UnitKey> units = LongStream.rangeClosed(1, 201).boxed()
                .flatMap(id -> Stream.of(new UnitKey(id, "EA"), new UnitKey(id, "BOX")))
                .collect(Collectors.toSet());
        when(repo.units(137L, search)).thenReturn(units);
        when(items.itemsWithExchangesByIds(eq(context), anySet())).thenAnswer(invocation -> {
            Set<Long> ids = invocation.getArgument(1);
            return ids.stream().collect(Collectors.toMap(id -> id, id -> item(id, BigDecimal.TEN)));
        });
        when(repo.headers(eq(137L), eq(search), anyMap(), eq(page))).thenReturn(Page.empty(page));
        service.refs(context, search, page);
        verify(items).itemsWithExchangesByIds(eq(context), anySet());
    }

    @Test
    void khongCoNguonKhongQueryBalanceVaKhongGoiMaster() {
        when(repo.units(137L, search)).thenReturn(Set.of());
        assertThat(service.refs(context, search, page)).isEmpty();
        verify(repo, never()).headers(any(), any(), anyMap(), any());
        verifyNoInteractions(items);
    }

    @ParameterizedTest
    @ValueSource(ints = {990, 1000})
    void linesTrangLonVanDocNguonVaEnrichTheoBatch(int size) {
        search.setGrCode("GR-1");
        PageRequest largePage = PageRequest.of(0, size);
        Map<UnitKey, BigDecimal> rates = Map.of(new UnitKey(20L, "EA"), BigDecimal.ONE);
        when(repo.units(137L, search)).thenReturn(rates.keySet());
        List<GrInvRefRepo.Balance> balances = LongStream.rangeClosed(1, size)
                .mapToObj(id -> new GrInvRefRepo.Balance(id, "GR-1", BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.TEN)).toList();
        Set<Long> ids = LongStream.rangeClosed(1, size).boxed().collect(Collectors.toSet());
        List<GrTransaction> sources = LongStream.rangeClosed(1, size)
                .<GrTransaction>mapToObj(id -> GrTransaction.builder().id(id).itemId(20L).unit("EA").build()).toList();
        when(repo.lines(137L, search, rates, largePage))
                .thenReturn(new PageImpl<>(balances, largePage, size + 10L));
        when(repo.transactions(137L, ids)).thenReturn(sources);

        Page<GrInvLineDTO> result = service.lines(context, search, largePage);

        assertThat(result.getContent()).hasSize(size);
        assertThat(result.getTotalElements()).isEqualTo(size + 10L);
        assertThat(result.getContent()).allSatisfy(row -> {
            assertThat(row.source().getHeaderCode()).isEqualTo("GR-1");
            assertThat(row.availableQuantity()).isEqualByComparingTo("10");
        });
        verify(repo).units(137L, search);
        verify(repo).lines(137L, search, rates, largePage);
        verify(repo).transactions(137L, ids);
        verifyNoMoreInteractions(repo);
        verifyNoInteractions(items);
    }

    @Test
    void linesQua1000VaRefsQua200BiChanTruocQuery() {
        search.setGrCode("GR-1");
        assertThatThrownBy(() -> service.lines(context, search, PageRequest.of(0, 1001)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.refs(context, search, PageRequest.of(0, 201)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(repo, items);
    }

    private ItemDTO item(Long id, BigDecimal rate) {
        return ItemDTO.builder().id(id).unit("EA").exchanges(List.of(
                ItemExchangeDTO.builder().fromUnit("BOX").toUnit("EA").rate(rate).build())).build();
    }
}
