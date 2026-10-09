package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.repository.ItemUsageRepository;
import com.xdp.po.service.support.EntityReferenceResolver;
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

@Service
@RequiredArgsConstructor
public class ItemUsageService {

    private final EntityReferenceResolver resolver;
    private final ItemUsageRepository repository;

    @Transactional(readOnly = true)
    public Map<String, Boolean> check(RequestContext context, String itemCode) {
        if (itemCode == null || itemCode.isBlank()) {
            throw new BusinessException(ValidationCode.item_usage_invalid_request);
        }
        return checkBatch(context, Set.of(itemCode)).get(itemCode);
    }

    @Transactional(readOnly = true)
    public Map<String, Map<String, Boolean>> checkBatch(RequestContext context, Set<String> itemCodes) {
        if (itemCodes == null || itemCodes.isEmpty() || itemCodes.size() > 1000
                || itemCodes.stream().anyMatch(code -> code == null || code.isBlank())) {
            throw new BusinessException(ValidationCode.item_usage_invalid_request);
        }
        // Resolve một lần cho cả tập. Không trả false khi service tham chiếu lỗi
        // hoặc thiếu hàng hóa: caller chưa có bằng chứng để cho phép đổi đơn vị.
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
        // Repository phải trả đủ sáu cờ cho từng Item. Thiếu dữ liệu cũng phải
        // lỗi nghiệp vụ có bản dịch, không gửi map null rồi để caller tự suy đoán.
        if (usages == null || itemIds.stream().anyMatch(id -> usages.get(id) == null
                || !usages.get(id).keySet().equals(ItemUsageRepository.SOURCES)
                || usages.get(id).values().stream().anyMatch(value -> value == null))) {
            throw new BusinessException(ValidationCode.item_usage_response_invalid);
        }
        Map<String, Map<String, Boolean>> result = new LinkedHashMap<>();
        for (String code : itemCodes) {
            result.put(code, Map.copyOf(usages.get(items.get(code).getId())));
        }
        return result;
    }

    private BusinessException usageFailure(ValidationCode code, RuntimeException cause) {
        BusinessException failure = new BusinessException(code);
        failure.addSuppressed(cause);
        return failure;
    }
}
