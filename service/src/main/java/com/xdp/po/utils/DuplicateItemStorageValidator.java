package com.xdp.po.utils;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import org.apache.commons.lang3.StringUtils;

import java.util.*;

/**
 * Chặn trùng mã sản phẩm trên cùng một phiếu PR, PO, GR khi các dòng có cùng
 * Nhà máy, Kho và Vị trí (áp dụng cho nhánh beta_th).
 */
public final class DuplicateItemStorageValidator {

    private DuplicateItemStorageValidator() {
    }

    public static <Z extends BaseTransactionDTO> void validateForSave(
            String headerCode,
            boolean showError,
            Collection<Z> existingLines,
            List<Z> requestRecords,
            Map<Long, Z> mergedById,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (requestRecords == null || requestRecords.isEmpty()) {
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
                if (existing != null && !existing.isNew()
                        && (existing.getId() == null || !updatedIds.contains(existing.getId()))) {
                    ItemStorageKey key = keyOf(existing);
                    if (key != null) {
                        seen.add(key);
                    }
                }
            }
        }

        for (Z record : requestRecords) {
            if (record == null) {
                continue;
            }
            Z effective = (mergedById != null && record.getId() != null)
                    ? mergedById.getOrDefault(record.getId(), record)
                    : record;
            ItemStorageKey key = keyOf(effective);
            if (key != null && !seen.add(key)) {
                Long checkId = record.getCheckId() != null ? record.getCheckId() : record.getId();
                String item = label(StringUtils.firstNonBlank(
                        record.getItemCode(), effective.getItemCode(),
                        record.getItemName(), effective.getItemName(),
                        Objects.toString(effective.getItemId(), Objects.toString(record.getItemId(), null))
                ));
                ValidateUtils.handleInfoMessages(
                        showError, infoMessages, checkId, "item",
                        ValidationCode.transaction_duplicate_item_storage, label(headerCode), item
                );
            }
        }
    }

    public static void validatePrEntities(String headerCode, Collection<PrTransaction> lines) {
        if (lines == null || lines.isEmpty()) return;
        Set<ItemStorageKey> seen = new HashSet<>();
        for (PrTransaction l : lines) {
            if (l != null) checkEntity(headerCode, l.getItemId(), l.getItemName(), l.getSiteId(), l.getWarehouseId(), null, seen);
        }
    }

    public static void validatePoEntities(String headerCode, Collection<PoTransaction> lines) {
        if (lines == null || lines.isEmpty()) return;
        Set<ItemStorageKey> seen = new HashSet<>();
        for (PoTransaction l : lines) {
            if (l != null) checkEntity(headerCode, l.getItemId(), l.getItemName(), l.getSiteId(), l.getWarehouseId(), null, seen);
        }
    }

    public static void validateGrEntities(String headerCode, Collection<GrTransaction> lines) {
        if (lines == null || lines.isEmpty()) return;
        Set<ItemStorageKey> seen = new HashSet<>();
        for (GrTransaction l : lines) {
            if (l != null) checkEntity(headerCode, l.getItemId(), l.getItemName(), l.getSiteId(), l.getWarehouseId(), l.getLocation(), seen);
        }
    }

    private static void checkEntity(
            String headerCode, Long itemId, String itemName, Long siteId, Long warehouseId,
            String location, Set<ItemStorageKey> seen
    ) {
        ItemStorageKey key = buildKey(idOrCode(itemId, null), idOrCode(siteId, null), idOrCode(warehouseId, null), normalizeLocation(location));
        if (key != null && !seen.add(key)) {
            throw new BusinessException(
                    ValidationCode.transaction_duplicate_item_storage,
                    label(headerCode),
                    label(StringUtils.firstNonBlank(itemName, Objects.toString(itemId, null)))
            );
        }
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
}
