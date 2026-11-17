package com.xdp.po.integration;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.service.support.ItemExchangeConversionEngine;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants.ValidationCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Quy đổi số lượng nghiệp vụ dựa trên cấu hình Item và exchanges của MD SDK.
 * Đảm bảo các luồng tính toán số dư/tham chiếu trong PO luôn chính xác và nhất quán với Kho và MD.
 */
@Service
@RequiredArgsConstructor
public class MdItemExchangeService {

    private final MdPoCatalog mdCatalog;

    public Map<Long, ItemDTO> loadMdItemsWithExchanges(RequestContext context, Set<Long> ids) {
        return mdCatalog.itemsWithExchangesByIds(context, ids);
    }

    public Optional<ItemDTO> loadMdItemWithExchanges(RequestContext context, Long id) {
        return id == null ? Optional.empty()
                : Optional.ofNullable(loadMdItemsWithExchanges(context, Set.of(id)).get(id));
    }

    public Optional<ItemDTO> loadMdItemWithExchanges(RequestContext context, String code) {
        return code == null || code.isBlank() ? Optional.empty()
                : Optional.ofNullable(mdCatalog.itemsWithExchangesByCodes(context, Set.of(code)).get(code));
    }

    public BigDecimal convertQuantity(RequestContext context, String code, String fromUnit, BigDecimal quantity) {
        ItemDTO item = requireItem(loadMdItemWithExchanges(context, code));
        return convertQuantity(context, code, fromUnit, quantity, item);
    }

    public BigDecimal convertQuantity(RequestContext context, String code, String fromUnit,
                                      BigDecimal quantity, ItemDTO item) {
        if (item == null) {
            throw new BusinessException(ValidationCode.item_exchange_item_config_missing, code);
        }
        if (item.getUnit() == null || item.getUnit().isEmpty()) {
            throw new BusinessException(ValidationCode.item_exchange_base_unit_missing, code);
        }
        return convertQuantity(context, code, fromUnit, item.getUnit(), quantity, item);
    }

    public BigDecimal convertQuantity(RequestContext context, String code, String fromUnit,
                                      String toUnit, BigDecimal quantity) {
        return convertQuantity(context, code, fromUnit, toUnit, quantity,
                requireItem(loadMdItemWithExchanges(context, code)));
    }

    public BigDecimal convertQuantity(RequestContext context, Long id, String fromUnit,
                                      String toUnit, BigDecimal quantity) {
        return convertQuantity(id, fromUnit, toUnit, quantity,
                requireItem(loadMdItemWithExchanges(context, id)));
    }

    public BigDecimal convertQuantity(Long id, String fromUnit, String toUnit, BigDecimal quantity, ItemDTO item) {
        if (item == null) {
            throw new BusinessException(ValidationCode.item_exchange_item_config_missing, Objects.toString(id, ""));
        }
        return ItemExchangeConversionEngine.convert(id, fromUnit, toUnit, quantity, item);
    }

    public BigDecimal convertQuantity(RequestContext context, String code, String fromUnit,
                                      String toUnit, BigDecimal quantity, ItemDTO item) {
        if (item == null) {
            throw new BusinessException(ValidationCode.item_exchange_item_config_missing, code);
        }
        return ItemExchangeConversionEngine.convert(code, fromUnit, toUnit, quantity, item);
    }

    public Map<String, BigDecimal> convertToAll(ItemDTO item, BigDecimal quantity, String fromUnit) {
        return ItemExchangeConversionEngine.convertToAll(item, quantity, fromUnit);
    }

    public Map<String, BigDecimal> convertDirectFromBase(ItemDTO item, BigDecimal quantity) {
        return ItemExchangeConversionEngine.convertDirectFromBase(item, quantity);
    }

    private ItemDTO requireItem(Optional<ItemDTO> selected) {
        return selected.orElseThrow(() -> new BusinessException(ValidationCode.item_not_found_or_inactive));
    }
}

