package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.po.dto.ItemPriceBankDTO;
import com.xdp.po.model.ItemPriceBank;
import com.xdp.po.repository.ItemPriceBankRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ItemPriceBankService {

    private final ItemPriceBankRepo repo;
    private final EntityReferenceResolver entityReferenceResolver;
    private final ExecuteCrmMdService executeCrmMdService;

    @Transactional
    public void create(RequestContext context, Long poId, Map<String, Map<String, ItemPriceBankDTO>> req) {
        if (req == null || req.isEmpty()) return;
        // Caller truyền itemId đã resolve từ dòng PO; phần ghi giá không gọi lại Inventory.
        List<ItemPriceBankDTO> prices = req.values().stream()
                .filter(itemPrices -> !ObjectUtils.isEmpty(itemPrices))
                .flatMap(itemPrices -> itemPrices.values().stream())
                .filter(price -> price.getUnitCost() != null)
                .toList();
        if (prices.isEmpty()) return;
        for (ItemPriceBankDTO price : prices) {
            if (price.getItemId() == null || price.getItemId() <= 0) {
                throw new BusinessException(ValidationCode.po_transaction_not_found_item);
            }
        }

        Set<String> suppliers = req.keySet();
        List<ItemPriceBank> exists = repo.findByCompanyIdAndSupplierIn(context.getCompanyId(), suppliers);

        Map<String, Map<Long, ItemPriceBank>> existMap = new HashMap<>();
        for (ItemPriceBank e : exists) {
            existMap.computeIfAbsent(e.getSupplier(), k -> new HashMap<>()).put(e.getItemId(), e);
        }

        Map<Long, ItemPriceBank> saves = new LinkedHashMap<>();

        for (Map.Entry<String, Map<String, ItemPriceBankDTO>> entry : req.entrySet()) {
            String supplier = entry.getKey();
            Map<String, ItemPriceBankDTO> itemPriceBankMap = entry.getValue();
            if (ObjectUtils.isEmpty(itemPriceBankMap)) continue;
            Map<Long, ItemPriceBank> supplierPrices = existMap.computeIfAbsent(supplier, key -> new HashMap<>());

            for (Map.Entry<String, ItemPriceBankDTO> itemPriceBank : itemPriceBankMap.entrySet()) {
                BigDecimal cost = itemPriceBank.getValue().getUnitCost();
                String unit = itemPriceBank.getValue().getUnit();

                if (cost == null) continue;

                Long itemId = itemPriceBank.getValue().getItemId();
                ItemPriceBank item = supplierPrices.get(itemId);

                if (item == null) {
                    item = ItemPriceBank.of(context, poId, cost, cost, cost, supplier, itemId, unit);
                    supplierPrices.put(itemId, item);
                } else {
                    if (item.getMinCost() == null || cost.compareTo(item.getMinCost()) < 0)
                        item.setMinCost(cost);
                    if (item.getMaxCost() == null || cost.compareTo(item.getMaxCost()) > 0)
                        item.setMaxCost(cost);

                    item.setLastCost(cost);
                }

                // Nhiều code cùng tham chiếu một Item chỉ ghi một dòng giá của nhà cung cấp.
                saves.put(item.getId(), item);
            }
        }

        if (!saves.isEmpty()) {
            repo.saveAll(saves.values());
        }
    }

    @Transactional(readOnly = true)
    public List<ItemPriceBankDTO> list(RequestContext context, Map<String, Object> payload) {
        List<String> suppliers = MapUtils.getObjectToList(payload, "suppliers");
        List<String> itemCodes = MapUtils.getObjectToList(payload, "itemCodes");
        if (suppliers.isEmpty()) {
            suppliers.add("#");
        }
        Set<Long> itemIds = itemCodes.isEmpty()
                ? Set.of(-1L)
                : entityReferenceResolver.resolveItemIdsByCodes(context, itemCodes);
        if (!itemCodes.isEmpty() && itemIds.isEmpty()) return List.of();

        String rawKeyword = MapUtils.getString(payload, "keyword");
        String keyword = StringUtils.isBlank(rawKeyword) ? "#" : rawKeyword.trim();
        boolean isFilterKeyword = !"#".equals(keyword);

        // 1. Query database theo companyId, itemIds, suppliers
        List<ItemPriceBank> result = repo.list(context.getCompanyId(), itemIds, suppliers);
        if (ObjectUtils.isEmpty(result)) {
            return List.of();
        }

        // 2. Tra cứu Master Data Hàng hóa (Mã & Tên) cho tập kết quả DB
        Set<Long> resultItemIds = result.stream()
                .map(ItemPriceBank::getItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, ItemDTO> items = resultItemIds.isEmpty()
                ? Map.of()
                : entityReferenceResolver.getItemsMapByIds(context, resultItemIds);

        // 3. Tra cứu Master Data Nhà cung cấp (Mã & Tên) cho tập kết quả DB
        Set<String> supplierCodes = result.stream()
                .map(ItemPriceBank::getSupplier)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toSet());

        Map<String, VendorDTO> vendorMap = supplierCodes.isEmpty()
                ? Map.of()
                : executeCrmMdService.getVendorByMap(context, supplierCodes);

        final String lowerKw = keyword.toLowerCase(Locale.ROOT);

        // 4. Lọc trong Memory theo Mã hàng, Tên hàng, Mã NCC, Tên NCC & Map ra DTO
        return result.stream()
                .filter(row -> {
                    if (!isFilterKeyword) return true;
                    ItemDTO item = items.get(row.getItemId());
                    String itemCode = item != null ? item.getCode() : null;
                    String itemName = item != null ? item.getName() : null;
                    String supplierCode = row.getSupplier();
                    VendorDTO vendor = vendorMap.get(supplierCode);
                    String supplierName = vendor != null ? (vendor.getNameViPri()) : null;

                    return containsIgnoreCase(itemCode, lowerKw)
                            || containsIgnoreCase(itemName, lowerKw)
                            || containsIgnoreCase(supplierCode, lowerKw)
                            || containsIgnoreCase(supplierName, lowerKw);
                })
                .map(row -> {
                    ItemDTO item = items.get(row.getItemId());
                    String itemCode = item != null ? item.getCode() : null;
                    String itemName = item != null ? item.getName() : null;
                    String supplierCode = row.getSupplier();
                    VendorDTO vendor = vendorMap.get(supplierCode);
                    String supplierName = vendor != null ? (vendor.getNameViPri()) : null;

                    return ItemPriceBankDTO.from(row, itemCode, itemName, supplierName);
                })
                .toList();
    }

    private boolean containsIgnoreCase(String str, String lowerSearchStr) {
        return str != null && str.toLowerCase(Locale.ROOT).contains(lowerSearchStr);
    }

    @Transactional(readOnly = true)
    public ItemPriceBankDTO findLatestByItem(RequestContext context, String itemCode) {
        Long itemId = entityReferenceResolver.resolveItemId(context, itemCode);
        if (itemId < 0) return null;
        return ItemPriceBankDTO.from(repo.findTopByCompanyIdAndItemIdOrderByLastUpdateDesc(context.getCompanyId(), itemId), itemCode);
    }

}
