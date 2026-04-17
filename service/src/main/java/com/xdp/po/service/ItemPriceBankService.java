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

@Service
@RequiredArgsConstructor
public class ItemPriceBankService {

    private final ItemPriceBankRepo repo;

    @Transactional
    public void create(RequestContext context, Long poId, Map<String, Map<Long, ItemPriceBankDTO>> req) {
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
            Map<Long, ItemPriceBankDTO> itemPriceBankMap = entry.getValue();
            if (ObjectUtils.isEmpty(itemPriceBankMap)) continue;

            for (var itemPriceBank : itemPriceBankMap.entrySet()) {
                Long itemId = itemPriceBank.getKey();
                BigDecimal cost = itemPriceBank.getValue().getUnitCost();
                String unit = itemPriceBank.getValue().getUnit();

                if (cost == null) continue;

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
    public List<ItemPriceBank> list(RequestContext context, Map<String, Object> payload) {
        List<String> suppliers = MapUtils.getObjectToList(payload, "suppliers");
        List<Long> itemIds = MapUtils.getLongs(payload, "itemIds", new ArrayList<>());
        if (suppliers.isEmpty()) {
            suppliers.add("#");
        }
        if (itemIds.isEmpty()) {
            itemIds.add(0L);
        }
        return repo.list(context.getCompanyId(), itemIds, suppliers);
    }

    @Transactional(readOnly = true)
    public ItemPriceBank findLatestByItem(RequestContext context, Long itemId) {
        return repo.findTopByCompanyIdAndItemIdOrderByLastUpdateDesc(context.getCompanyId(), itemId);
    }

}
