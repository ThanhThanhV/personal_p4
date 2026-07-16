package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.ItemPriceBankDTO;
import com.xdp.po.model.ItemPriceBank;
import com.xdp.po.repository.ItemPriceBankRepo;
import com.xdp.po.utils.MapUtils;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

import com.xdp.po.service.support.EntityReferenceResolver;

@Service
@RequiredArgsConstructor
public class ItemPriceBankService {

    private final ItemPriceBankRepo repo;
    private final EntityReferenceResolver entityReferenceResolver;

    @Transactional
    public void create(RequestContext context, Long poId, Map<String, Map<String, ItemPriceBankDTO>> req) {
        if (req == null || req.isEmpty()) return;
        Set<String> suppliers = req.keySet();
        List<ItemPriceBank> exists = repo.findByCompanyIdAndSupplierIn(context.getCompanyId(), suppliers);

        Map<String, Map<Long, ItemPriceBank>> existMap = new HashMap<>();
        for (ItemPriceBank e : exists) {
            existMap.computeIfAbsent(e.getSupplier(), k -> new HashMap<>()).put(e.getItemId(), e);
        }

        List<ItemPriceBank> saves = new ArrayList<>();

        for (var entry : req.entrySet()) {
            String supplier = entry.getKey();
            Map<String, ItemPriceBankDTO> itemPriceBankMap = entry.getValue();
            if (ObjectUtils.isEmpty(itemPriceBankMap)) continue;

            for (var itemPriceBank : itemPriceBankMap.entrySet()) {
                String itemCode = itemPriceBank.getKey();
                BigDecimal cost = itemPriceBank.getValue().getUnitCost();
                String unit = itemPriceBank.getValue().getUnit();

                if (cost == null) continue;

                Long itemId = entityReferenceResolver.resolveItemId(context, itemCode);
                ItemPriceBank item =
                        existMap.getOrDefault(supplier, Map.of()).get(itemId);

                if (item == null) {
                    item = ItemPriceBank.of(context, poId, cost, cost, cost, supplier, itemId, unit);
                } else {
                    if (item.getMinCost() == null || cost.compareTo(item.getMinCost()) < 0)
                        item.setMinCost(cost);
                    if (item.getMaxCost() == null || cost.compareTo(item.getMaxCost()) > 0)
                        item.setMaxCost(cost);

                    item.setLastCost(cost);
                }

                saves.add(item);
            }
        }

        if (!saves.isEmpty()) {
            repo.saveAll(saves);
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
        List<ItemPriceBank> result = repo.list(context.getCompanyId(), itemIds, suppliers);
        Map<Long, com.xdp.scm_inv.sdk.dto.ItemDTO> items = entityReferenceResolver.getItemsMapByIds(
                context, result.stream().map(ItemPriceBank::getItemId).filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet()));
        return result.stream().map(row -> ItemPriceBankDTO.from(row,
                Optional.ofNullable(items.get(row.getItemId())).map(com.xdp.scm_inv.sdk.dto.ItemDTO::getCode).orElse(null))).toList();
    }

    @Transactional(readOnly = true)
    public ItemPriceBankDTO findLatestByItem(RequestContext context, String itemCode) {
        Long itemId = entityReferenceResolver.resolveItemId(context, itemCode);
        if (itemId < 0) return null;
        return ItemPriceBankDTO.from(repo.findTopByCompanyIdAndItemIdOrderByLastUpdateDesc(context.getCompanyId(), itemId), itemCode);
    }

}
