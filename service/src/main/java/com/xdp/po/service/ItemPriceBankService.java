package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.CompareUtil;
import com.xdp.po.model.ItemPriceBank;
import com.xdp.po.repository.ItemPriceBankRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.util.*;

@Service
@RequiredArgsConstructor
public class ItemPriceBankService {
    private final ItemPriceBankRepo repo;

    @Transactional
    public void create(Long companyId, Long poId, Map<String, Map<Long, Double>> req) {
        if (req == null || req.isEmpty()) {
            return;
        }
        Set<String> suppliers = req.keySet();
        List<ItemPriceBank> exists = repo.findByCompanyIdAndSupplierIn(companyId, suppliers);
        List<ItemPriceBank> saves = new ArrayList<>();
        for (String supplier: req.keySet()) {
            Map<Long, Double> items = req.get(supplier);
            if (items == null || items.isEmpty()) {
                continue;
            }
            List<ItemPriceBank> itemExists = exists.stream()
                    .filter(e -> CompareUtil.compare(e.getSupplier(), supplier))
                    .toList();
            for (Long itemId: items.keySet()) {
                Double cost = items.getOrDefault(itemId, 0D);
                ItemPriceBank item = itemExists.stream()
                        .filter(e -> CompareUtil.compare(e.getItemId(), itemId))
                        .findFirst()
                        .orElse(null);
                if (item == null) {
                    item = ItemPriceBank.of(companyId, itemId, cost, supplier, poId);
                } else {
                    Double currentCost = item.getCost() != null ? item.getCost() : 0D;
                    if (cost < currentCost) {
                        item.setCost(cost);
                        item.setPoId(poId);
                        item.setLastUpdate(new Date());
                    } else {
                        continue;
                    }
                }
                saves.add(item);
            }
        }
        if (!saves.isEmpty()) {
            repo.saveAll(saves);
        }
    }

    @Transactional(readOnly = true)
    public List<ItemPriceBank> getBySupplier(Long companyId, String supplier) {
        return repo.findByCompanyIdAndSupplier(companyId, supplier);
    }

    @Transactional(readOnly = true)
    public List<ItemPriceBank> getBySupplierIds(Long companyId, Map<String, Object> payload) {
        if (!payload.containsKey("suppliers")) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }
        List<String> suppliers= MapUtils.getObjectToList(payload, "suppliers");
        return repo.findByCompanyIdAndSupplierIn(companyId, new HashSet<>(suppliers));
    }
}
