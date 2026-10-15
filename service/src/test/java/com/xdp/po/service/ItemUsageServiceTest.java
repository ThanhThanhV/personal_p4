package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.repository.ItemUsageRepository;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ItemUsageServiceTest {

    private final EntityReferenceResolver resolver = mock(EntityReferenceResolver.class);
    private final ItemUsageRepository repository = mock(ItemUsageRepository.class);
    private final ItemUsageService service = new ItemUsageService(resolver, repository);
    private final RequestContext context = RequestContext.of(10L, "user");

    @Test
    void unknownItemCannotBeReportedAsUnused() {
        when(resolver.getItemsMapByCodes(context, Set.of("UNKNOWN"))).thenReturn(Map.of());
        assertThatThrownBy(() -> service.check(context, "UNKNOWN")).isInstanceOf(BusinessException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void batchResolvesAllCodesOnceAndQueriesAllIdsOnceInCallerTenant() {
        Set<String> codes = Set.of("ITEM-01", "ITEM-02");
        when(resolver.getItemsMapByCodes(context, codes)).thenReturn(Map.of(
                "ITEM-01", ItemDTO.builder().id(100L).code("ITEM-01").build(),
                "ITEM-02", ItemDTO.builder().id(101L).code("ITEM-02").build()));
        when(repository.checkBatch(10L, Set.of(100L, 101L)))
                .thenReturn(Map.of(100L, sources(true), 101L, sources(false)));

        Map<String, Map<String, Boolean>> result = service.checkBatch(context, codes);

        assertThat(result.get("ITEM-01")).containsEntry("PR", true);
        assertThat(result.get("ITEM-02")).containsEntry("PR", false);
        verify(resolver).getItemsMapByCodes(context, codes);
        verify(repository).checkBatch(10L, Set.of(100L, 101L));
        verifyNoMoreInteractions(resolver, repository);
    }

    @Test
    void invalidBatchReturnsLocalizedBusinessCodeWithoutIo() {
        assertBusinessCode(() -> service.checkBatch(context, null), ValidationCode.item_usage_invalid_request);
        assertBusinessCode(() -> service.checkBatch(context, Set.of()), ValidationCode.item_usage_invalid_request);
        assertBusinessCode(() -> service.checkBatch(context, Set.of(" ")), ValidationCode.item_usage_invalid_request);
        Set<String> tooMany = IntStream.range(0, 1001).mapToObj(index -> "ITEM-" + index).collect(Collectors.toSet());
        assertBusinessCode(() -> service.checkBatch(context, tooMany), ValidationCode.item_usage_invalid_request);
        assertBusinessCode(() -> service.check(context, null), ValidationCode.item_usage_invalid_request);
        verifyNoInteractions(resolver, repository);
    }

    @Test
    void missingItemsHaveSpecificCodeAndSortedItemCodes() {
        when(resolver.getItemsMapByCodes(context, Set.of("B", "A"))).thenReturn(Map.of());
        assertThatThrownBy(() -> service.checkBatch(context, Set.of("B", "A")))
                .isInstanceOfSatisfying(BusinessException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo(ValidationCode.item_usage_items_not_found.getCode());
                    assertThat(exception.getArgs()).containsExactly("A, B");
                });
        verifyNoInteractions(repository);
    }

    @Test
    void resolveFailureHasLocalizedCodeAndPreservesCause() {
        IllegalStateException cause = new IllegalStateException("Inventory unavailable");
        when(resolver.getItemsMapByCodes(context, Set.of("ITEM-01"))).thenThrow(cause);
        assertThatThrownBy(() -> service.check(context, "ITEM-01"))
                .isInstanceOfSatisfying(BusinessException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo(ValidationCode.item_usage_resolve_failed.getCode());
                    assertThat(exception.getSuppressed()).containsExactly(cause);
                });
        verifyNoInteractions(repository);
    }

    @Test
    void databaseFailureHasLocalizedCode() {
        resolveOne();
        when(repository.checkBatch(10L, Set.of(100L))).thenThrow(new IllegalStateException("DB unavailable"));
        assertBusinessCode(() -> service.check(context, "ITEM-01"), ValidationCode.item_usage_query_failed);
    }

    @Test
    void incompleteResponseCannotBeReturnedAsUnused() {
        resolveOne();
        when(repository.checkBatch(10L, Set.of(100L))).thenReturn(Map.of());
        assertBusinessCode(() -> service.check(context, "ITEM-01"), ValidationCode.item_usage_response_invalid);
        when(repository.checkBatch(10L, Set.of(100L))).thenReturn(Map.of(100L, Map.of("PR", false)));
        assertBusinessCode(() -> service.check(context, "ITEM-01"), ValidationCode.item_usage_response_invalid);
        Map<String, Boolean> incomplete = sources(false);
        incomplete.put("PR", null);
        when(repository.checkBatch(10L, Set.of(100L))).thenReturn(Map.of(100L, incomplete));
        assertBusinessCode(() -> service.check(context, "ITEM-01"), ValidationCode.item_usage_response_invalid);
    }

    private void resolveOne() {
        when(resolver.getItemsMapByCodes(context, Set.of("ITEM-01")))
                .thenReturn(Map.of("ITEM-01", ItemDTO.builder().id(100L).code("ITEM-01").build()));
    }

    private static Map<String, Boolean> sources(boolean prUsed) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        ItemUsageRepository.SOURCES.forEach(source -> result.put(source, false));
        result.put("PR", prUsed);
        return result;
    }

    private static void assertBusinessCode(Runnable operation, ValidationCode code) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getCode()).isEqualTo(code.getCode()));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {1, 2, 5})
    void detailedBatchLoadsDocumentOnceAndKeepsCodeAndStatusTogether(int status) {
        Set<String> codes = Set.of("ITEM-01", "ITEM-02");
        when(resolver.getItemsMapByCodes(context, codes)).thenReturn(Map.of(
                "ITEM-01", ItemDTO.builder().id(100L).code("ITEM-01").build(),
                "ITEM-02", ItemDTO.builder().id(101L).code("ITEM-02").build()));
        when(repository.checkBatch(10L, Set.of(100L, 101L)))
                .thenReturn(Map.of(100L, sources(true), 101L, sources(false)));
        when(repository.findBlockingDocuments(10L, Set.of(100L)))
                .thenReturn(Map.of(100L, new ItemUsageRepository.Document("PR-01", status)));
        var result = service.checkDetailsBatch(context, codes);
        assertThat(result.get("ITEM-01").documentCode()).isEqualTo("PR-01");
        assertThat(result.get("ITEM-01").documentStatus()).isEqualTo(status);
        assertThat(result.get("ITEM-02").documentCode()).isNull();
        assertThat(result.get("ITEM-02").documentStatus()).isNull();
        verify(resolver).getItemsMapByCodes(context, codes);
        verify(repository).checkBatch(10L, Set.of(100L, 101L));
        verify(repository).findBlockingDocuments(10L, Set.of(100L));
        verifyNoMoreInteractions(resolver, repository);
    }

    @Test
    void referenceOnlyBatchDoesNotQueryOrInventDocument() {
        resolveOne();
        Map<String, Boolean> flags = sources(false);
        flags.put("PRICE_LIST", true);
        when(repository.checkBatch(10L, Set.of(100L))).thenReturn(Map.of(100L, flags));
        var result = service.checkDetailsBatch(context, Set.of("ITEM-01"));
        assertThat(result.get("ITEM-01").sources()).containsEntry("PRICE_LIST", true);
        assertThat(result.get("ITEM-01").documentCode()).isNull();
        assertThat(result.get("ITEM-01").documentStatus()).isNull();
        verify(repository).checkBatch(10L, Set.of(100L));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void missingDocumentAndQueryFailureCannotMeanUnused() {
        resolveOne();
        when(repository.checkBatch(10L, Set.of(100L))).thenReturn(Map.of(100L, sources(true)));
        when(repository.findBlockingDocuments(10L, Set.of(100L))).thenReturn(Map.of());
        assertBusinessCode(() -> service.checkDetailsBatch(context, Set.of("ITEM-01")),
                ValidationCode.item_usage_response_invalid);
        when(repository.findBlockingDocuments(10L, Set.of(100L))).thenThrow(new IllegalStateException("DB unavailable"));
        assertBusinessCode(() -> service.checkDetailsBatch(context, Set.of("ITEM-01")),
                ValidationCode.item_usage_query_failed);
    }

}
