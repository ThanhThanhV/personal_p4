package com.xdp.po.integration;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.md.sdk.dto.SiteDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.md.sdk.dto.record.CategoryRecords;
import com.xdp.md.sdk.dto.record.ItemRecords;
import com.xdp.md.sdk.dto.request.CategoryRequests;
import com.xdp.md.sdk.dto.request.ItemRequests;
import com.xdp.md.sdk.dto.request.StorageRequests;
import com.xdp.md.sdk.dto.PurGroupDTO;
import com.xdp.md.sdk.dto.PurOrgDTO;
import com.xdp.md.sdk.dto.PurOrgByUserDTO;
import com.xdp.md.sdk.shared.CategorySharedService;
import com.xdp.md.sdk.shared.ItemSharedService;
import com.xdp.md.sdk.shared.PurGroupSharedService;
import com.xdp.md.sdk.shared.PurOrgSharedService;
import com.xdp.md.sdk.shared.SiteSharedService;
import com.xdp.md.sdk.shared.WarehouseSharedService;
import com.xdp.md.sdk.utils.ApplicationConstants.CategoryMaster;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Tra cứu danh mục Master Data bằng MD SDK theo lô cho toàn bộ phân hệ PO.
 * Thay thế triệt để các client/API cũ của Kho (SharedItemAPI, SharedSiteAPI, SharedWarehouseAPI, ItemClient).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MdPoCatalog {

    private static final int ITEM_LIMIT = 500;

    private static final int STORAGE_LIMIT = 1000;

    private final CategorySharedService categorySharedService;

    private final ItemSharedService itemSharedService;

    private final SiteSharedService siteSharedService;

    private final WarehouseSharedService warehouseSharedService;

    private final PurOrgSharedService purOrgSharedService;

    private final PurGroupSharedService purGroupSharedService;

    public List<SiteDTO> allSites(RequestContext context) {
        return siteSharedService.list(context.getCompanyId(), context.getRequester(), StorageRequests.SearchRequest.all());
    }

    public List<WarehouseDTO> allWarehouses(RequestContext context) {
        return warehouseSharedService.list(context.getCompanyId(), context.getRequester(), StorageRequests.SearchRequest.all());
    }

    public List<CategoryDetailsDTO> allCategories(RequestContext context) {
        return allCategories(context, null);
    }

    private List<CategoryDetailsDTO> allCategories(RequestContext context, Set<String> types) {
        List<CategoryDetailsDTO> result = new ArrayList<>();
        for (int page = 0; ; page++) {
            CategoryRecords.PageRecord rows = categorySharedService.search(context.getCompanyId(), context.getRequester(),
                    new CategoryRequests.SearchRequest(types, null, -1, page, STORAGE_LIMIT, CategoryMaster.APPLICATION));
            result.addAll(rows.content());
            if (result.size() >= rows.total()) return result;
            if (rows.content().isEmpty()) throw new BusinessException(ValidationCode.request_invalid);
        }
    }

    public Map<Long, ItemDTO> itemsByIds(RequestContext context, Set<Long> ids) {
        return batches(ids, ITEM_LIMIT,
                batch -> itemSharedService.findMapByIds(context.getCompanyId(), context.getRequester(), batch));
    }

    public Map<String, ItemDTO> itemsByCodes(RequestContext context, Set<String> codes) {
        return batches(codes, ITEM_LIMIT,
                batch -> itemSharedService.findMapByCodes(context.getCompanyId(), context.getRequester(), batch));
    }

    public Map<String, ItemDTO> itemsByCodes(RequestContext context, Set<String> codes, boolean ignoreCase) {
        if (!ignoreCase) return itemsByCodes(context, codes);
        Map<String, ItemDTO> items = batches(codes, ITEM_LIMIT, batch -> itemSharedService.findMapByCodes(
                context.getCompanyId(), context.getRequester(), batch, true));
        Map<String, ItemDTO> result = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        result.putAll(items);
        return result;
    }

    public Map<Long, ItemDTO> itemsWithExchangesByIds(RequestContext context, Set<Long> ids) {
        Map<Long, ItemDTO> items = itemsByIds(context, ids);
        loadExchanges(context, items.values());
        return items;
    }

    public Map<String, ItemDTO> itemsWithExchangesByCodes(RequestContext context, Set<String> codes) {
        Map<String, ItemDTO> items = itemsByCodes(context, codes);
        loadExchanges(context, items.values());
        return items;
    }

    public void loadExchanges(RequestContext context, Collection<ItemDTO> items) {
        if (items == null || items.isEmpty()) return;
        Set<Long> ids = items.stream().map(ItemDTO::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) return;
        Map<Long, List<ItemExchangeDTO>> exchanges = batches(ids, ITEM_LIMIT,
                batch -> itemSharedService.findExchangeMapByItemIds(context.getCompanyId(), context.getRequester(), batch));
        for (ItemDTO item : items) {
            if (item.getId() != null) {
                item.setExchanges(exchanges.getOrDefault(item.getId(), List.of()));
            }
        }
    }

    public Map<Long, SiteDTO> sitesByIds(RequestContext context, Set<Long> ids) {
        return batches(ids, STORAGE_LIMIT,
                batch -> siteSharedService.findMapByIds(context.getCompanyId(), context.getRequester(), batch));
    }

    public Map<String, SiteDTO> sitesByCodes(RequestContext context, Set<String> codes) {
        return batches(codes, STORAGE_LIMIT,
                batch -> siteSharedService.findMapByCodes(context.getCompanyId(), context.getRequester(), batch));
    }

    public Map<Long, WarehouseDTO> warehousesByIds(RequestContext context, Set<Long> ids) {
        return batches(ids, STORAGE_LIMIT,
                batch -> warehouseSharedService.findMapByIds(context.getCompanyId(), context.getRequester(), batch));
    }

    public Map<String, WarehouseDTO> warehousesByCodes(RequestContext context, Set<String> codes) {
        return batches(codes, STORAGE_LIMIT,
                batch -> warehouseSharedService.findMapByCodes(context.getCompanyId(), context.getRequester(), batch));
    }

    public List<WarehouseDTO> warehousesBySiteIds(RequestContext context, Set<Long> siteIds) {
        if (siteIds == null || siteIds.isEmpty()) return List.of();
        return warehouseSharedService.getBySiteIds(context.getCompanyId(), context.getRequester(), siteIds);
    }

    public Map<Long, CategoryDetailsDTO> categoriesByIds(RequestContext context, Set<Long> ids) {
        return batches(ids, STORAGE_LIMIT,
                batch -> categorySharedService.mapByIds(context.getCompanyId(), context.getRequester(), batch));
    }

    public Set<Long> itemIdsByCodes(RequestContext context, Set<String> codes) {
        return itemsByCodes(context, codes).values().stream().map(ItemDTO::getId).collect(Collectors.toSet());
    }

    public Set<Long> siteIdsByCodes(RequestContext context, Set<String> codes) {
        return sitesByCodes(context, codes).values().stream().map(SiteDTO::getId).collect(Collectors.toSet());
    }

    public Set<Long> warehouseIdsByCodes(RequestContext context, Set<String> codes) {
        return warehousesByCodes(context, codes).values().stream().map(WarehouseDTO::getId).collect(Collectors.toSet());
    }

    public Set<Long> itemIdsForSqlLike(RequestContext context, String keyword, String code) {
        if (unfilteredText(keyword) && unfilteredText(code)) {
            return Set.of(-1L);
        }
        String providerKeyword = !unfilteredText(keyword) ? keyword : code;
        if (providerKeyword.indexOf('%') >= 0 || providerKeyword.indexOf('_') >= 0
                || providerKeyword.indexOf('\\') >= 0) {
            providerKeyword = null;
        }
        Set<Long> result = new HashSet<>();
        for (int page = 0; ; page++) {
            ItemRecords.PageRecord response = itemSharedService.searchV2(context.getCompanyId(), context.getRequester(),
                    new ItemRequests.SearchRequest(providerKeyword, -1, null, null, null, page, 200));
            for (ItemDTO item : response.content()) {
                if ((unfilteredText(keyword) || sqlContains(item.getCode(), keyword) || sqlContains(item.getName(), keyword))
                        && (unfilteredText(code) || sqlContains(item.getCode(), code))) {
                    result.add(item.getId());
                }
            }
            if ((long) (page + 1) * 200 >= response.total()) {
                return result;
            }
            if (response.content().isEmpty()) {
                throw new BusinessException(ValidationCode.request_invalid);
            }
        }
    }

    public boolean unfilteredText(String text) {
        return text == null || "#".equals(text);
    }

    public boolean sqlContains(String value, String pattern) {
        return sqlContains(value, pattern, true);
    }

    private boolean sqlContains(String value, String pattern, boolean ignoreCase) {
        if (value == null) return false;
        String sqlPattern = "%" + pattern + "%";
        StringBuilder regex = new StringBuilder(ignoreCase ? "(?isu)" : "(?su)");
        for (int index = 0; index < sqlPattern.length(); index++) {
            char character = sqlPattern.charAt(index);
            if (character == '\\' && index + 1 < sqlPattern.length()) {
                regex.append(Pattern.quote(String.valueOf(sqlPattern.charAt(++index))));
            } else if (character == '%') {
                regex.append(".*");
            } else if (character == '_') {
                regex.append('.');
            } else {
                regex.append(Pattern.quote(String.valueOf(character)));
            }
        }
        return value.matches(regex.toString());
    }

    private static <K, V> Map<K, V> batches(
            Set<K> selectors, int limit, Function<Set<K>, Map<K, V>> lookup) {
        Map<K, V> result = new HashMap<>();
        if (selectors == null || selectors.isEmpty()) {
            return result;
        }
        if (selectors.size() <= limit) {
            Map<K, V> fetched = lookup.apply(selectors);
            if (fetched != null) result.putAll(fetched);
            return result;
        }
        List<K> keys = new ArrayList<>(selectors);
        for (int start = 0; start < keys.size(); start += limit) {
            Map<K, V> fetched = lookup.apply(new HashSet<>(keys.subList(start, Math.min(start + limit, keys.size()))));
            if (fetched != null) result.putAll(fetched);
        }
        return result;
    }

    public Map<String, CategoryDetailsDTO> purTypesByCodes(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) return Map.of();
        return batches(codes, STORAGE_LIMIT, batch -> categorySharedService.mapByCodes(
                context.getCompanyId(), context.getRequester(), "pur-type", batch));
    }

    public Map<Long, CategoryDetailsDTO> purTypesByIds(RequestContext context, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        Map<Long, CategoryDetailsDTO> map = new HashMap<>(categoriesByIds(context, ids));
        map.entrySet().removeIf(e -> e.getValue() == null || !"pur-type".equals(e.getValue().getType()));
        return map;
    }

    public Map<String, CategoryDetailsDTO> purDeliveriesByCodes(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) return Map.of();
        return batches(codes, STORAGE_LIMIT, batch -> categorySharedService.mapByCodes(
                context.getCompanyId(), context.getRequester(), "pur-delivery", batch));
    }

    public Map<Long, CategoryDetailsDTO> purDeliveriesByIds(RequestContext context, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        Map<Long, CategoryDetailsDTO> map = new HashMap<>(categoriesByIds(context, ids));
        map.entrySet().removeIf(e -> e.getValue() == null || !"pur-delivery".equals(e.getValue().getType()));
        return map;
    }

    public List<CategoryDetailsDTO> allPurTypes(RequestContext context) {
        return allCategories(context, Set.of("pur-type"));
    }

    public List<CategoryDetailsDTO> allPurDeliveries(RequestContext context) {
        return allCategories(context, Set.of("pur-delivery"));
    }

    public PurOrgDTO purOrgById(RequestContext context, Long id) {
        return purOrgSharedService.getById(context.getCompanyId(), context.getRequester(), id);
    }

    public Map<Long, PurOrgDTO> purOrgsByIds(RequestContext context, Set<Long> ids) {
        return batches(ids, ITEM_LIMIT, batch -> purOrgSharedService.findMapByIds(
                context.getCompanyId(), context.getRequester(), batch));
    }

    public Map<String, PurOrgDTO> purOrgsByCodes(RequestContext context, Set<String> codes) {
        return batches(codes, ITEM_LIMIT, batch -> purOrgSharedService.findMapByCodes(
                context.getCompanyId(), context.getRequester(), batch));
    }

    public List<PurOrgDTO> allPurOrgs(RequestContext context, String keyword, Integer status) {
        return purOrgSharedService.list(context.getCompanyId(), context.getRequester(), keyword, status);
    }

    public List<PurOrgByUserDTO> purOrgsByUser(RequestContext context) {
        return purOrgSharedService.getListByUserWithGroups(context.getCompanyId(), context.getRequester());
    }

    public List<PurOrgDTO> purOrgsByGroup(RequestContext context, Long groupId) {
        return purOrgSharedService.getListByGroup(context.getCompanyId(), context.getRequester(), groupId);
    }

    public PurGroupDTO purGroupById(RequestContext context, Long id) {
        return purGroupSharedService.getById(context.getCompanyId(), context.getRequester(), id);
    }

    public Map<Long, PurGroupDTO> purGroupsByIds(RequestContext context, Set<Long> ids) {
        return batches(ids, ITEM_LIMIT, batch -> purGroupSharedService.findMapByIds(
                context.getCompanyId(), context.getRequester(), batch));
    }

    public Map<String, PurGroupDTO> purGroupsByCodes(RequestContext context, Set<String> codes) {
        return batches(codes, ITEM_LIMIT, batch -> purGroupSharedService.findMapByCodes(
                context.getCompanyId(), context.getRequester(), batch));
    }

    public List<PurGroupDTO> allPurGroups(RequestContext context, String keyword, Integer status) {
        return purGroupSharedService.list(context.getCompanyId(), context.getRequester(), keyword, status);
    }

    public List<PurGroupDTO> purGroupsByUser(RequestContext context) {
        return purGroupSharedService.getListByUser(context.getCompanyId(), context.getRequester());
    }

    public List<PurGroupDTO> purGroupsByOrgId(RequestContext context, Long orgId) {
        return purGroupSharedService.getListGroupByPurOrg(context.getCompanyId(), context.getRequester(), orgId);
    }
}

