package com.xdp.po.utils;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MessageContext;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import org.apache.commons.lang3.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Chặn trùng mã sản phẩm trên cùng một phiếu PR, PO, GR khi các dòng có cùng
 * Nhà máy, Kho và Vị trí. Bật/tắt qua cờ cấu hình
 * {@code nspace.validation.duplicate-item-storage.enabled} (mặc định {@code false}).
 */
public final class DuplicateItemStorageValidator {

    private static volatile boolean enabled = false;

    private DuplicateItemStorageValidator() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean enabled) {
        DuplicateItemStorageValidator.enabled = enabled;
    }

    public record CodeLookup(Map<Long, String> itemCodes, Map<Long, String> siteCodes, Map<Long, String> warehouseCodes) {
        public static final CodeLookup EMPTY = new CodeLookup(Map.of(), Map.of(), Map.of());
    }

    public static <Z extends BaseTransactionDTO> void validateForSave(
            boolean showError,
            Collection<Z> existingLines,
            List<Z> requestRecords,
            Map<Long, Z> mergedById,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (!enabled || requestRecords == null || requestRecords.isEmpty()) {
            return;
        }

        Set<Long> updatedIds = new HashSet<>();
        for (Z record : requestRecords) {
            if (record != null && record.getId() != null) {
                updatedIds.add(record.getId());
            }
        }

        Set<ItemStorageKey> seen = new HashSet<>();
        if (existingLines != null) {
            for (Z existing : existingLines) {
                if (existing != null && !existing.isNew() && !hasReference(existing)
                        && (existing.getId() == null || !updatedIds.contains(existing.getId()))) {
                    ItemStorageKey key = keyOf(existing);
                    if (key != null) {
                        seen.add(key);
                    }
                }
            }
        }

        Map<ItemStorageKey, DuplicateDetail> uniqueDuplicates = new LinkedHashMap<>();
        List<Long> duplicateCheckIds = new ArrayList<>();
        for (Z record : requestRecords) {
            if (record == null) {
                continue;
            }
            Z effective = (mergedById != null && record.getId() != null)
                    ? mergedById.getOrDefault(record.getId(), record)
                    : record;
            if (hasReference(record) || hasReference(effective)) {
                continue;
            }
            ItemStorageKey key = keyOf(effective);
            if (key != null && !seen.add(key)) {
                uniqueDuplicates.putIfAbsent(key, detailOf(record, effective));
                duplicateCheckIds.add(record.getCheckId() != null ? record.getCheckId() : record.getId());
            }
        }

        if (uniqueDuplicates.isEmpty()) {
            return;
        }

        ValidationCode code;
        Object[] args;
        if (uniqueDuplicates.size() == 1) {
            DuplicateDetail d = uniqueDuplicates.values().iterator().next();
            code = ValidationCode.transaction_duplicate_item_storage;
            args = new Object[]{d.item(), d.site(), d.warehouse(), locationSuffix(d.location())};
        } else {
            code = ValidationCode.transaction_duplicate_item_storage_multiple;
            args = new Object[]{formatEntries(uniqueDuplicates.values())};
        }

        for (Long checkId : duplicateCheckIds) {
            ValidateUtils.handleInfoMessages(showError, infoMessages, checkId, "item", code, args);
        }
    }

    public static void validatePrEntities(
            Collection<PrTransaction> lines, RequestContext context, EntityReferenceResolver resolver
    ) {
        if (!enabled || lines == null || lines.isEmpty()) return;
        Set<ItemStorageKey> seen = new HashSet<>();
        Map<ItemStorageKey, RawEntityDuplicate> dups = new LinkedHashMap<>();
        for (PrTransaction l : lines) {
            if (l != null) collectEntity(l.getItemId(), l.getItemName(), l.getSiteId(), l.getWarehouseId(), null, seen, dups);
        }
        throwIfDuplicate(dups, context, resolver);
    }

    public static void validatePoEntities(
            Collection<PoTransaction> lines, RequestContext context, EntityReferenceResolver resolver
    ) {
        if (!enabled || lines == null || lines.isEmpty()) return;
        Set<ItemStorageKey> seen = new HashSet<>();
        Map<ItemStorageKey, RawEntityDuplicate> dups = new LinkedHashMap<>();
        for (PoTransaction l : lines) {
            if (l != null && !hasReference(l.getRefId(), l.getRefCode(), l.getRefHeaderCode())) {
                collectEntity(l.getItemId(), l.getItemName(), l.getSiteId(), l.getWarehouseId(), null, seen, dups);
            }
        }
        throwIfDuplicate(dups, context, resolver);
    }

    public static void validateGrEntities(
            Collection<GrTransaction> lines, RequestContext context, EntityReferenceResolver resolver
    ) {
        if (!enabled || lines == null || lines.isEmpty()) return;
        Set<ItemStorageKey> seen = new HashSet<>();
        Map<ItemStorageKey, RawEntityDuplicate> dups = new LinkedHashMap<>();
        for (GrTransaction l : lines) {
            if (l != null && !hasReference(l.getRefId(), l.getRefCode(), l.getRefHeaderCode())) {
                collectEntity(l.getItemId(), l.getItemName(), l.getSiteId(), l.getWarehouseId(), l.getLocation(), seen, dups);
            }
        }
        throwIfDuplicate(dups, context, resolver);
    }

    public static boolean hasReference(BaseTransactionDTO dto) {
        return dto != null && hasReference(dto.getRefId(), dto.getRefCode(), dto.getRefHeaderCode());
    }

    public static boolean hasReference(Long refId, String refCode, String refHeaderCode) {
        return (refId != null && refId > 0)
                || StringUtils.isNotBlank(refCode)
                || StringUtils.isNotBlank(refHeaderCode);
    }

    private static void collectEntity(
            Long itemId, String itemName, Long siteId, Long warehouseId, String location,
            Set<ItemStorageKey> seen, Map<ItemStorageKey, RawEntityDuplicate> dups
    ) {
        ItemStorageKey key = buildKey(idOrCode(itemId, null), idOrCode(siteId, null), idOrCode(warehouseId, null), normalizeLocation(location));
        if (key != null && !seen.add(key)) {
            dups.putIfAbsent(key, new RawEntityDuplicate(itemId, itemName, siteId, warehouseId, locationLabel(null, location)));
        }
    }

    private static void throwIfDuplicate(
            Map<ItemStorageKey, RawEntityDuplicate> dups, RequestContext context, EntityReferenceResolver resolver
    ) {
        if (dups.isEmpty()) {
            return;
        }
        CodeLookup lookup = (resolver != null && context != null)
                ? Objects.requireNonNullElse(resolver.resolveItemStorageCodes(
                        context,
                        dups.values().stream().map(RawEntityDuplicate::itemId).filter(Objects::nonNull).collect(Collectors.toSet()),
                        dups.values().stream().map(RawEntityDuplicate::siteId).filter(Objects::nonNull).collect(Collectors.toSet()),
                        dups.values().stream().map(RawEntityDuplicate::warehouseId).filter(Objects::nonNull).collect(Collectors.toSet())
                ), CodeLookup.EMPTY)
                : CodeLookup.EMPTY;

        List<DuplicateDetail> details = dups.values().stream()
                .map(d -> new DuplicateDetail(
                        label(StringUtils.firstNonBlank(lookup.itemCodes().get(d.itemId()), d.itemName(), Objects.toString(d.itemId(), null))),
                        label(StringUtils.firstNonBlank(lookup.siteCodes().get(d.siteId()), Objects.toString(d.siteId(), null))),
                        label(StringUtils.firstNonBlank(lookup.warehouseCodes().get(d.warehouseId()), Objects.toString(d.warehouseId(), null))),
                        d.location()
                ))
                .toList();

        if (details.size() == 1) {
            DuplicateDetail d = details.get(0);
            throw new BusinessException(
                    ValidationCode.transaction_duplicate_item_storage,
                    d.item(), d.site(), d.warehouse(), locationSuffix(d.location())
            );
        }
        throw new BusinessException(
                ValidationCode.transaction_duplicate_item_storage_multiple,
                formatEntries(details)
        );
    }

    private static String formatEntries(Collection<DuplicateDetail> details) {
        return details.stream()
                .map(d -> MessageContext.getMessage(
                        ValidationCode.transaction_duplicate_item_storage_entry.getMsg(),
                        new Object[]{d.item(), d.site(), d.warehouse(), locationSuffix(d.location())}))
                .collect(Collectors.joining("\n"));
    }

    private static String locationSuffix(String location) {
        if (StringUtils.isBlank(location)) {
            return "";
        }
        return MessageContext.getMessage("transaction.validate.duplicate_item_storage.location", new Object[]{location});
    }

    private static DuplicateDetail detailOf(BaseTransactionDTO record, BaseTransactionDTO effective) {
        String item = label(StringUtils.firstNonBlank(
                record.getItemCode(), effective.getItemCode(),
                record.getItemName(), effective.getItemName(),
                Objects.toString(effective.getItemId(), Objects.toString(record.getItemId(), null))
        ));
        String site = label(StringUtils.firstNonBlank(
                record.getSiteCode(), effective.getSiteCode(),
                Objects.toString(effective.getSiteId(), Objects.toString(record.getSiteId(), null))
        ));
        String warehouse = label(StringUtils.firstNonBlank(
                record.getWarehouseCode(), effective.getWarehouseCode(),
                Objects.toString(effective.getWarehouseId(), Objects.toString(record.getWarehouseId(), null))
        ));
        String locText = effective instanceof GrTransactionDTO gr && StringUtils.isNotBlank(gr.getLocation())
                ? gr.getLocation()
                : StringUtils.firstNonBlank(
                        record instanceof GrTransactionDTO rgr ? rgr.getLocation() : null,
                        effective.getLocationCode(),
                        record.getLocationCode()
                );
        Long locId = effective.getLocationId() != null ? effective.getLocationId() : record.getLocationId();
        return new DuplicateDetail(item, site, warehouse, locationLabel(locId, locText));
    }

    private static String locationLabel(Long locationId, String locationCode) {
        if (StringUtils.isNotBlank(locationCode) && !"0".equals(locationCode.trim())) {
            return locationCode.trim();
        }
        return (locationId != null && locationId > 0) ? locationId.toString() : null;
    }

    private static ItemStorageKey keyOf(BaseTransactionDTO dto) {
        String locText = dto instanceof GrTransactionDTO gr && StringUtils.isNotBlank(gr.getLocation())
                ? gr.getLocation()
                : dto.getLocationCode();
        String locKey = dto.getLocationId() != null && dto.getLocationId() > 0
                ? "ID:" + dto.getLocationId()
                : normalizeLocation(locText);
        return buildKey(
                idOrCode(dto.getItemId(), dto.getItemCode()),
                idOrCode(dto.getSiteId(), dto.getSiteCode()),
                idOrCode(dto.getWarehouseId(), dto.getWarehouseCode()),
                locKey
        );
    }

    private static ItemStorageKey buildKey(String item, String site, String warehouse, String location) {
        return (item == null || site == null || warehouse == null)
                ? null
                : new ItemStorageKey(item, site, warehouse, location);
    }

    private static String idOrCode(Long id, String code) {
        if (id != null && id > 0) return "ID:" + id;
        return StringUtils.isNotBlank(code) ? "CODE:" + code.trim().toUpperCase(Locale.ROOT) : null;
    }

    private static String normalizeLocation(String locationCode) {
        if (StringUtils.isBlank(locationCode)) return null;
        String trimmed = locationCode.trim();
        return "0".equals(trimmed) ? null : "CODE:" + trimmed.toUpperCase(Locale.ROOT);
    }

    private static String label(String value) {
        return StringUtils.isNotBlank(value) ? value.trim() : "-";
    }

    private record ItemStorageKey(String item, String site, String warehouse, String location) {
    }

    private record DuplicateDetail(String item, String site, String warehouse, String location) {
    }

    private record RawEntityDuplicate(Long itemId, String itemName, Long siteId, Long warehouseId, String location) {
    }
}
