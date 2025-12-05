package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.po.model.ItemPriceBank;
import com.xdp.po.repository.ItemPriceBankRepo;
import com.xdp.po.utils.MapUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ItemPriceBankService {

    private final ItemPriceBankRepo repo;

    @Transactional
    public void create(Long companyId, Long poId, Map<String, Map<Long, BigDecimal>> req) {
        if (req == null || req.isEmpty()) {
            return;
        }
        Set<String> suppliers = req.keySet();
        List<ItemPriceBank> exists = repo.findByCompanyIdAndSupplierIn(companyId, suppliers);
        List<ItemPriceBank> saves = new ArrayList<>();
        for (String supplier : req.keySet()) {
            Map<Long, BigDecimal> items = req.get(supplier);
            if (items == null || items.isEmpty()) {
                continue;
            }
            List<ItemPriceBank> itemExists = exists.stream()
                    .filter(e -> CompareUtil.compare(e.getSupplier(), supplier))
                    .toList();
            for (Long itemId : items.keySet()) {
                BigDecimal cost = items.getOrDefault(itemId, BigDecimal.ZERO);
                ItemPriceBank item = itemExists.stream()
                        .filter(e -> CompareUtil.compare(e.getItemId(), itemId))
                        .findFirst()
                        .orElse(null);
                if (item == null) {
                    item = ItemPriceBank.of(companyId, poId, cost, cost, cost, supplier, itemId);
                } else {
                    BigDecimal maxCost = item.getMaxCost();
                    BigDecimal minCost = item.getMinCost();
                    if (cost.compareTo(minCost) < 0) {
                        item.setMinCost(cost);
                    }
                    if (cost.compareTo(maxCost) > 0) {
                        item.setMaxCost(cost);
                    }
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
