package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.repository.ItemUsageRepository;
import com.xdp.po.dto.response.ItemUsageResponse.Details;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Resolve Item mot lan va doc usage mot lan cho ca batch; khong I/O trong vong map. */
@Service
@RequiredArgsConstructor
public class ItemUsageService {

    private static final Set<Integer> DOCUMENT_STATUSES = Set.of(ApplicationConstants.STATUS_APPROVED,
            ApplicationConstants.STATUS_PENDING, ApplicationConstants.STATUS_NEW);

    private final EntityReferenceResolver resolver;
    private final ItemUsageRepository repository;

    @Transactional(readOnly = true)
    public Map<String, Boolean> check(RequestContext context, String itemCode) {
        if (itemCode == null || itemCode.isBlank()) {
            throw new BusinessException(ValidationCode.item_usage_invalid_request);
        }
        return checkBatch(context, Set.of(itemCode)).get(itemCode);
    }

    /** Loi resolve, DB hoac thieu co usage phai chan thay doi Item, khong coi la chua su dung. */
    @Transactional(readOnly = true)
    public Map<String, Map<String, Boolean>> checkBatch(RequestContext context, Set<String> itemCodes) {
        UsageSnapshot snapshot = loadBatch(context, itemCodes);
        Map<String, Map<String, Boolean>> result = new LinkedHashMap<>();
        for (String code : itemCodes) {
            result.put(code, Map.copyOf(snapshot.usages().get(snapshot.items().get(code).getId())));
        }
        return result;
    }

    private record UsageSnapshot(Map<String, ItemDTO> items, Map<Long, Map<String, Boolean>> usages) {
    }

    /** Dung lai snapshot da resolve; endpoint cu khong tao them DTO/map chi tiet phieu. */
    private UsageSnapshot loadBatch(RequestContext context, Set<String> itemCodes) {
        if (itemCodes == null || itemCodes.isEmpty() || itemCodes.size() > 1000
                || itemCodes.stream().anyMatch(code -> code == null || code.isBlank())) {
            throw new BusinessException(ValidationCode.item_usage_invalid_request);
        }
        // Resolve mot lan cho ca tap. Khong tra false khi service tham chieu loi
        // hoac thieu hang hoa: caller chua co bang chung de cho phep doi don vi.
        Map<String, ItemDTO> items;
        try {
            items = resolver.getItemsMapByCodes(context, itemCodes);
        } catch (RuntimeException exception) {
            throw usageFailure(ValidationCode.item_usage_resolve_failed, exception);
        }
        List<String> missingCodes = itemCodes.stream()
                .filter(code -> items == null || items.get(code) == null
                        || items.get(code).getId() == null || items.get(code).getId() <= 0)
                .sorted()
                .toList();
        if (!missingCodes.isEmpty()) {
            throw new BusinessException(ValidationCode.item_usage_items_not_found, String.join(", ", missingCodes));
        }
        Set<Long> itemIds = itemCodes.stream().map(code -> items.get(code).getId()).collect(Collectors.toSet());
        Map<Long, Map<String, Boolean>> usages;
        try {
            usages = repository.checkBatch(context.getCompanyId(), itemIds);
        } catch (RuntimeException exception) {
            throw usageFailure(ValidationCode.item_usage_query_failed, exception);
        }
        // Repository phai tra du bay co cho tung Item. Thieu du lieu cung phai
        // loi nghiep vu co ban dich, khong gui map null roi de caller tu suy doan.
        if (usages == null || itemIds.stream().anyMatch(id -> usages.get(id) == null
                || !usages.get(id).keySet().equals(ItemUsageRepository.SOURCES)
                || usages.get(id).values().stream().anyMatch(value -> value == null))) {
            throw new BusinessException(ValidationCode.item_usage_response_invalid);
        }
        return new UsageSnapshot(items, usages);
    }

    /** Ngung su dung can ma/trang thai phieu that; resolve va doc theo batch, khong query trong loop. */
    @Transactional(readOnly = true)
    public Map<String, Details> checkDetailsBatch(RequestContext context, Set<String> itemCodes) {
        UsageSnapshot snapshot = loadBatch(context, itemCodes);
        Map<Long, Map<String, Boolean>> usages = snapshot.usages();
        Set<Long> documentItemIds = usages.keySet().stream()
                .filter(id -> ItemUsageRepository.DOCUMENT_SOURCES.stream()
                        .anyMatch(source -> usages.get(id).get(source)))
                .collect(Collectors.toSet());
        Map<Long, ItemUsageRepository.Document> documents;
        try {
            documents = documentItemIds.isEmpty() ? Map.of()
                    : repository.findBlockingDocuments(context.getCompanyId(), documentItemIds);
        } catch (RuntimeException exception) {
            throw usageFailure(ValidationCode.item_usage_query_failed, exception);
        }
        if (documents == null || !documents.keySet().equals(documentItemIds)
                || documents.values().stream().anyMatch(document -> document == null || document.code() == null
                        || document.code().isBlank() || document.status() == null
                        || !DOCUMENT_STATUSES.contains(document.status()))) {
            throw new BusinessException(ValidationCode.item_usage_response_invalid);
        }
        Map<String, Details> result = new LinkedHashMap<>();
        for (String code : itemCodes) {
            Long id = snapshot.items().get(code).getId();
            ItemUsageRepository.Document document = documents.get(id);
            result.put(code, new Details(Map.copyOf(usages.get(id)),
                    document == null ? null : document.code(), document == null ? null : document.status()));
        }
        return result;
    }

    private BusinessException usageFailure(ValidationCode code, RuntimeException cause) {
        BusinessException failure = new BusinessException(code);
        failure.addSuppressed(cause);
        return failure;
    }
}
