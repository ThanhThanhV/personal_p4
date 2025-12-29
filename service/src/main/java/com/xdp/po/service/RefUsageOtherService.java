package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.utils.UnitConverter;
import com.xdp.scm_po.sdk.dto.RefUsageOtherDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class RefUsageOtherService {

    static final double EPSILON = 1e-6;

    final RefUsageRepo refUsageRepo;
    final PrTransactionRepo prTransactionRepo;
    final PoTransactionRepo poTransactionRepo;
    final GrTransactionRepo grTransactionRepo;

    final ItemClient itemClient;

    record SourceKey(String type, String code, Long transId) {
    }

    record ItemMaps(Map<Long, ItemDTO> itemById, Map<String, ItemDTO> itemByCode
    ) {
    }

    @Getter
    @AllArgsConstructor
    static class SourceInfo {
        String sourceType;
        String sourceCode;
        Long sourceTransId;

        String itemCode;
        Double baseQuantity;
        String baseUnit;
    }

    @Transactional
    public void processSave(RequestContext context, List<RefUsageOtherDTO> DTOs) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return;
        }

        // Nhom theo Source
        Map<SourceKey, List<RefUsageOtherDTO>> grouped = DTOs.stream()
                .collect(Collectors.groupingBy(dto ->
                        new SourceKey(dto.getSourceType(), dto.getSourceCode(), dto.getSourceTransId())
                ));

        // Validate
        Map<String, RefUsage> existingUsageMap = validateAndLoadUsages(context, DTOs);

        // Load tong da dung
        Map<SourceKey, Double> usedMap = loadUsedQuantity(context, grouped.keySet());

        // Load du lieu nguon
        Map<SourceKey, SourceInfo> sourceMap = loadSourceInfo(context, grouped.keySet());

        // Load du lieu Item
        ItemMaps itemMaps = loadTargetItems(context, DTOs);

        // Validate
        for (var entry : grouped.entrySet()) {
            SourceKey key = entry.getKey();
            List<RefUsageOtherDTO> list = entry.getValue();

            SourceInfo source = sourceMap.get(key);
            if (ObjectUtils.isEmpty(source)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_source_with_key, key);
            }

            double used = usedMap.getOrDefault(key, 0.0);
            double requestBase = 0.0;

            for (RefUsageOtherDTO dto : list) {
                ItemDTO itemDTO = resolveTargetItem(dto, itemMaps);
                convertDTOToBase(dto, itemDTO);

                requestBase += dto.getBaseQuantity();
            }

            double remain = source.getBaseQuantity() - used;

            if (requestBase > remain + EPSILON) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_check_value_remain_quantity,
                        key.type(), key.code(), source.getBaseUnit(), remain, requestBase
                );
            }
        }

        // Luu du lieu
        List<RefUsage> entities =
                DTOs.stream()
                        .map(dto -> {
                            String key = dto.buildUsageKey();
                            RefUsage existing = existingUsageMap.get(key);
                            if (ObjectUtils.isNotEmpty(existing)) {
                                existing.update(context, dto);
                                return existing;
                            }
                            return RefUsage.of(context, dto);
                        })
                        .toList();

        refUsageRepo.saveAll(entities);
    }

    @Transactional
    public void processCancel(RequestContext context, List<RefUsageOtherDTO> DTOs) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return;
        }

        // Load target item
        ItemMaps itemMaps = loadTargetItems(context, DTOs);

        // Load ref_usage goc
        Map<String, RefUsage> usageMap = loadActiveRefUsage(context, DTOs);

        // Cancel tung DTO
        for (RefUsageOtherDTO dto : DTOs) {
            String key = dto.buildUsageKey();

            RefUsage usage = usageMap.get(key);
            if (ObjectUtils.isEmpty(usage)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found, key);
            }

            ItemDTO item = resolveTargetItem(dto, itemMaps);

            // convert rollback quantity → base
            Map<String, Double> exchange = UnitConverter.convertAll(item, dto.getUnit(), dto.getQuantity());

            double cancelBaseQuantity = exchange.getOrDefault(usage.getBaseUnit(), 0.0);
            double remain = usage.getBaseQuantity() - cancelBaseQuantity;

            if (remain < -EPSILON) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_check_value_cancel_overflow,
                        key,
                        cancelBaseQuantity,
                        usage.getBaseQuantity()
                );
            }

            // Update usage
            usage.setBaseQuantity(Math.max(0, remain));
            usage.setQuantity(usage.getQuantity() - dto.getQuantity());
        }

        refUsageRepo.saveAll(usageMap.values());
    }

    private Map<String, RefUsage> validateAndLoadUsages(
            RequestContext context,
            List<RefUsageOtherDTO> DTOs
    ) {
        Set<String> usageKeys = DTOs.stream().map(RefUsageOtherDTO::buildUsageKey).collect(Collectors.toSet());

        Map<String, RefUsage> usageMap = new HashMap<>();

        try (Stream<RefUsage> stream = refUsageRepo.findExistingUsageKeys(context.getCompanyId(), usageKeys)) {
            stream.forEach(usage -> {
                // Validate quantity
                if (ObjectUtils.isNotEmpty(usage.getBaseQuantity()) && usage.getBaseQuantity() > EPSILON) {
                    throw new BusinessException(
                            ApplicationConstants.ValidationCode.ref_usage_validate_exists_data_with_key,
                            usage.buildUsageKey()
                    );
                }

                usageMap.put(usage.buildUsageKey(), usage);
            });
        }

        return usageMap;
    }

    private Map<SourceKey, Double> loadUsedQuantity(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        if (keys.isEmpty()) {
            return Map.of();
        }

        Set<String> keyStrings = keys.stream()
                .map(k -> String.format("%s#%s#%s", k.type, k.code, k.transId))
                .collect(Collectors.toSet());

        return refUsageRepo
                .findBySources(context.getCompanyId(), keyStrings)
                .filter(u -> ObjectUtils.isNotEmpty(u.getBaseQuantity()) && u.getBaseQuantity() > EPSILON)
                .collect(Collectors.groupingBy(
                        u -> new SourceKey(
                                u.getSourceType(),
                                u.getSourceCode(),
                                u.getSourceTransId()
                        ),
                        Collectors.summingDouble(RefUsage::getBaseQuantity)
                ));
    }

    private Map<String, RefUsage> loadActiveRefUsage(
            RequestContext context,
            List<RefUsageOtherDTO> DTOs
    ) {
        Set<String> keys = DTOs.stream().map(RefUsageOtherDTO::buildUsageKey).collect(Collectors.toSet());

        if (keys.isEmpty()) {
            return Map.of();
        }

        try (Stream<RefUsage> stream = refUsageRepo.findExistingUsageKeys(context.getCompanyId(), keys)) {
            return stream
                    .filter(u -> ObjectUtils.isNotEmpty(u.getBaseQuantity()) && u.getBaseQuantity() > EPSILON)
                    .collect(Collectors.toMap(
                            RefUsage::buildUsageKey,
                            Function.identity(),
                            (u1, u2) -> u1
                    ));
        }
    }

    private Map<SourceKey, SourceInfo> loadSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> result = new HashMap<>();

        Map<String, Set<SourceKey>> grouped =
                keys.stream().collect(Collectors.groupingBy(SourceKey::type, Collectors.toSet()));

        grouped.forEach((type, typeKeys) -> {
            if (BusinessType.PR.getValue().equals(type)) {
                result.putAll(loadPrSourceInfo(context, typeKeys));
            } else if (BusinessType.PO.getValue().equals(type)) {
                result.putAll(loadPoSourceInfo(context, typeKeys));
            } else if (BusinessType.GR.getValue().equals(type)) {
                result.putAll(loadGrSourceInfo(context, typeKeys));
            }
        });
        return result;
    }

    private Map<SourceKey, SourceInfo> loadPrSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> map = new HashMap<>();

        Set<Long> transIds = keys.stream().map(SourceKey::transId).collect(Collectors.toSet());

        if (transIds.isEmpty()) return map;

        List<PrTransaction> prTransactions = prTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), transIds).toList();

        Set<Long> itemIds = prTransactions.stream().map(PrTransaction::getItemId).collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = itemClient.getMapByIds(context, itemIds);

        for (PrTransaction pr : prTransactions) {
            ItemDTO item = itemMap.get(pr.getItemId());

            Map<String, Double> exchange =
                    UnitConverter.convertAll(item, pr.getUnit(), pr.getQuantity());

            String baseUnit = item.getUnit();
            double baseQty = exchange.get(baseUnit);

            SourceKey key = new SourceKey(BusinessType.PR.getValue(), pr.getHeaderCode(), pr.getId());

            map.put(key,
                    new SourceInfo(
                            BusinessType.PR.getValue(),
                            pr.getHeaderCode(),
                            pr.getId(),
                            pr.getItemCode(),
                            baseQty,
                            baseUnit
                    )
            );
        }
        return map;
    }

    private Map<SourceKey, SourceInfo> loadPoSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> map = new HashMap<>();

        Set<Long> transIds = keys.stream()
                .map(SourceKey::transId)
                .collect(Collectors.toSet());

        if (transIds.isEmpty()) return map;

        List<PoTransaction> poTransactions = poTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), transIds).toList();

        Set<Long> itemIds = poTransactions.stream().map(PoTransaction::getItemId).collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = itemClient.getMapByIds(context, itemIds);

        for (PoTransaction po : poTransactions) {
            ItemDTO item = itemMap.get(po.getItemId());

            Map<String, Double> exchange = UnitConverter.convertAll(item, po.getUnit(), po.getQuantity());
            String baseUnit = item.getUnit();
            double baseQty = exchange.get(baseUnit);

            SourceKey key = new SourceKey(BusinessType.PO.getValue(), po.getHeaderCode(), po.getId());

            map.put(key,
                    new SourceInfo(
                            BusinessType.PO.getValue(),
                            po.getHeaderCode(),
                            po.getId(),
                            po.getItemCode(),
                            baseQty,
                            baseUnit
                    )
            );
        }
        return map;
    }

    private Map<SourceKey, SourceInfo> loadGrSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> map = new HashMap<>();

        Set<Long> transIds = keys.stream()
                .map(SourceKey::transId)
                .collect(Collectors.toSet());

        if (transIds.isEmpty()) return map;

        List<GrTransaction> grTransactions = grTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), transIds).toList();

        Set<Long> itemIds = grTransactions.stream().map(GrTransaction::getItemId).collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = itemClient.getMapByIds(context, itemIds);

        for (GrTransaction gr : grTransactions) {
            ItemDTO item = itemMap.get(gr.getItemId());

            Map<String, Double> exchange = UnitConverter.convertAll(item, gr.getUnit(), gr.getQuantity());
            String baseUnit = item.getUnit();
            double baseQty = exchange.get(baseUnit);

            SourceKey key = new SourceKey(BusinessType.GR.getValue(), gr.getHeaderCode(), gr.getId());

            map.put(key,
                    new SourceInfo(
                            BusinessType.GR.getValue(),
                            gr.getHeaderCode(),
                            gr.getId(),
                            gr.getItemCode(),
                            baseQty,
                            baseUnit
                    )
            );
        }
        return map;
    }

    private void convertDTOToBase(RefUsageOtherDTO dto, ItemDTO itemDTO) {
        Map<String, Double> exchange = UnitConverter.convertAll(itemDTO, dto.getUnit(), dto.getQuantity());
        dto.setBaseUnit(itemDTO.getUnit());
        dto.setBaseQuantity(exchange.getOrDefault(itemDTO.getUnit(), 0.0));
    }

    private ItemMaps loadTargetItems(RequestContext context, List<RefUsageOtherDTO> DTOs) {
        Set<Long> targetItemIds =
                DTOs.stream()
                        .map(RefUsageOtherDTO::getTargetItemId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

        Set<String> targetItemCodes =
                DTOs.stream()
                        .map(RefUsageOtherDTO::getTargetItemCode)
                        .filter(StringUtils::hasText)
                        .collect(Collectors.toSet());

        Map<Long, ItemDTO> itemById = ObjectUtils.isEmpty(targetItemIds) ? Map.of() : itemClient.getMapByIds(context, targetItemIds);

        Map<String, ItemDTO> itemByCode = ObjectUtils.isEmpty(targetItemCodes) ? Map.of() : itemClient.getMapByCodes(context, targetItemCodes);

        return new ItemMaps(itemById, itemByCode);
    }


    private ItemDTO resolveTargetItem(RefUsageOtherDTO dto, ItemMaps itemMaps) {
        if (ObjectUtils.isNotEmpty(dto.getTargetItemId())) {
            ItemDTO item = itemMaps.itemById.get(dto.getTargetItemId());
            if (ObjectUtils.isEmpty(item)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item_with_id, String.valueOf(dto.getTargetItemId()));
            }
            return item;
        }

        if (StringUtils.hasText(dto.getTargetItemCode())) {
            ItemDTO item = itemMaps.itemByCode.get(dto.getTargetItemCode());
            if (ObjectUtils.isNotEmpty(item)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item_with_code, dto.getTargetItemCode());
            }
            return item;
        }

        throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_blank_target_item);
    }

}
