package com.xdp.po.service.support;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.*;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import com.xdp.scm_po.sdk.dto.PoOpenSupplyDTO;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Chuẩn hóa tham chiếu Item/Site/Warehouse giữa API và database.
 *
 * <p>Database chỉ lưu ID, trong khi FE và file import cũ vẫn có thể truyền code.
 * Resolver giữ tương thích theo quy tắc:</p>
 * <ol>
 *     <li>Có code hợp lệ: resolve code sang ID và ưu tiên kết quả này.</li>
 *     <li>Không truyền code: dùng ID mà client truyền.</li>
 *     <li>Code được truyền nhưng không tồn tại: dùng sentinel -2 để query trả rỗng,
 *     không fallback nhầm sang ID được truyền cùng request.</li>
 *     <li>Không có cả code và ID: dùng sentinel -1 để repository bỏ qua bộ lọc.</li>
 * </ol>
 *
 * <p>Khi trả response, resolver tra master data theo ID để bổ sung lại code/name,
 * giúp FE cũ không bị thay đổi contract.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EntityReferenceResolver {

    private final ItemClient itemClient;
    private final SiteClient siteClient;
    private final WarehouseClient warehouseClient;

    /** Chuẩn hóa ba cặp code/ID trên search DTO trước khi gọi repository. */
    public <S extends BasicSearch> S resolveSearchReferences(RequestContext context, S search) {
        search.setItemId(resolveItemFilterId(context, search.getItemCode(), search.getItemId()));
        search.setSiteId(resolveSiteFilterId(context, search.getSiteCode(), search.getSiteId()));
        search.setWarehouseId(resolveWarehouseFilterId(context, search.getWarehouseCode(), search.getWarehouseId()));
        return search;
    }

    public Long resolveItemFilterId(RequestContext context, String code, Long id) {
        return resolveSearchId(code, id, value -> resolveItemIdsByCodes(context, Set.of(value)));
    }

    public Long resolveSiteFilterId(RequestContext context, String code, Long id) {
        return resolveSearchId(code, id, value -> resolveSiteIdsByCodes(context, Set.of(value)));
    }

    public Long resolveWarehouseFilterId(RequestContext context, String code, Long id) {
        return resolveSearchId(code, id, value -> resolveWarehouseIdsByCodes(context, Set.of(value)));
    }

    private Long resolveSearchId(String code, Long id, java.util.function.Function<String, Set<Long>> codeResolver) {
        if (StringUtils.isNotBlank(code) && !"#".equals(code)) {
            Set<Long> resolvedIds = codeResolver.apply(code);
            return resolvedIds.isEmpty() ? -2L : resolvedIds.iterator().next();
        }
        return id == null ? -1L : id;
    }

    public Long resolveSiteId(RequestContext context, String siteCode) {
        if (org.apache.commons.lang3.StringUtils.isBlank(siteCode) || "#".equals(siteCode)) return -1L;
        List<SiteDTO> sites = siteClient.getByCode(context, siteCode);
        return sites.isEmpty() ? -1L : sites.getFirst().getId();
    }

    public Long resolveItemId(RequestContext context, String itemCode) {
        if (org.apache.commons.lang3.StringUtils.isBlank(itemCode) || "#".equals(itemCode)) return -1L;
        List<ItemDTO> items = itemClient.getByCode(context, itemCode);
        return items.isEmpty() ? -1L : items.getFirst().getId();
    }

    public Long resolveWarehouseId(RequestContext context, String warehouseCode) {
        if (org.apache.commons.lang3.StringUtils.isBlank(warehouseCode) || "#".equals(warehouseCode)) return -1L;
        List<WarehouseDTO> warehouses = warehouseClient.getByCode(context, warehouseCode);
        return warehouses.isEmpty() ? -1L : warehouses.getFirst().getId();
    }

    public void resolvePoTransactions(RequestContext context, Collection<PoTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = new HashSet<>();
        Set<Long> itemIds = new HashSet<>();
        Set<String> siteCodes = new HashSet<>();
        Set<Long> siteIds = new HashSet<>();
        Set<String> warehouseCodes = new HashSet<>();
        Set<Long> warehouseIds = new HashSet<>();

        for (PoTransactionDTO dto : dtos) {
            if (StringUtils.isNotBlank(dto.getItemCode())) itemCodes.add(dto.getItemCode());
            if (dto.getItemId() != null) itemIds.add(dto.getItemId());

            if (StringUtils.isNotBlank(dto.getSiteCode())) siteCodes.add(dto.getSiteCode());
            if (dto.getSiteId() != null) siteIds.add(dto.getSiteId());

            if (StringUtils.isNotBlank(dto.getWarehouseCode())) warehouseCodes.add(dto.getWarehouseCode());
            if (dto.getWarehouseId() != null) warehouseIds.add(dto.getWarehouseId());
        }

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        Map<String, SiteDTO> siteByCodeMap = siteCodes.isEmpty() ? Map.of() : siteClient.getMapByCodes(context, siteCodes);
        Map<Long, SiteDTO> siteByIdMap = siteIds.isEmpty() ? Map.of() : siteClient.getMapByIds(context, siteIds);

        Map<String, WarehouseDTO> warehouseByCodeMap = warehouseCodes.isEmpty() ? Map.of() : warehouseClient.getMapByCodes(context, warehouseCodes);
        Map<Long, WarehouseDTO> warehouseByIdMap = warehouseIds.isEmpty() ? Map.of() : warehouseClient.getMapByIds(context, warehouseIds);

        for (PoTransactionDTO dto : dtos) {
            // Resolve Item
            ItemDTO item = null;
            if (StringUtils.isNotBlank(dto.getItemCode())) {
                item = itemByCodeMap.get(dto.getItemCode());
            }
            if (item == null && dto.getItemId() != null) {
                item = itemByIdMap.get(dto.getItemId());
            }
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }

            // Resolve Site
            SiteDTO site = null;
            if (StringUtils.isNotBlank(dto.getSiteCode())) {
                site = siteByCodeMap.get(dto.getSiteCode());
            }
            if (site == null && dto.getSiteId() != null) {
                site = siteByIdMap.get(dto.getSiteId());
            }
            if (site != null) {
                dto.setSiteCode(site.getCode());
                dto.setSiteId(site.getId());
            }

            // Resolve Warehouse
            WarehouseDTO warehouse = null;
            if (StringUtils.isNotBlank(dto.getWarehouseCode())) {
                warehouse = warehouseByCodeMap.get(dto.getWarehouseCode());
            }
            if (warehouse == null && dto.getWarehouseId() != null) {
                warehouse = warehouseByIdMap.get(dto.getWarehouseId());
            }
            if (warehouse != null) {
                dto.setWarehouseCode(warehouse.getCode());
                dto.setWarehouseId(warehouse.getId());
            }
        }
    }

    public void resolvePrTransactions(RequestContext context, Collection<PrTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = new HashSet<>();
        Set<Long> itemIds = new HashSet<>();
        Set<String> siteCodes = new HashSet<>();
        Set<Long> siteIds = new HashSet<>();
        Set<String> warehouseCodes = new HashSet<>();
        Set<Long> warehouseIds = new HashSet<>();

        for (PrTransactionDTO dto : dtos) {
            if (StringUtils.isNotBlank(dto.getItemCode())) itemCodes.add(dto.getItemCode());
            if (dto.getItemId() != null) itemIds.add(dto.getItemId());

            if (StringUtils.isNotBlank(dto.getSiteCode())) siteCodes.add(dto.getSiteCode());
            if (dto.getSiteId() != null) siteIds.add(dto.getSiteId());

            if (StringUtils.isNotBlank(dto.getWarehouseCode())) warehouseCodes.add(dto.getWarehouseCode());
            if (dto.getWarehouseId() != null) warehouseIds.add(dto.getWarehouseId());
        }

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        Map<String, SiteDTO> siteByCodeMap = siteCodes.isEmpty() ? Map.of() : siteClient.getMapByCodes(context, siteCodes);
        Map<Long, SiteDTO> siteByIdMap = siteIds.isEmpty() ? Map.of() : siteClient.getMapByIds(context, siteIds);

        Map<String, WarehouseDTO> warehouseByCodeMap = warehouseCodes.isEmpty() ? Map.of() : warehouseClient.getMapByCodes(context, warehouseCodes);
        Map<Long, WarehouseDTO> warehouseByIdMap = warehouseIds.isEmpty() ? Map.of() : warehouseClient.getMapByIds(context, warehouseIds);

        for (PrTransactionDTO dto : dtos) {
            // Resolve Item
            ItemDTO item = null;
            if (StringUtils.isNotBlank(dto.getItemCode())) {
                item = itemByCodeMap.get(dto.getItemCode());
            }
            if (item == null && dto.getItemId() != null) {
                item = itemByIdMap.get(dto.getItemId());
            }
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }

            // Resolve Site
            SiteDTO site = null;
            if (StringUtils.isNotBlank(dto.getSiteCode())) {
                site = siteByCodeMap.get(dto.getSiteCode());
            }
            if (site == null && dto.getSiteId() != null) {
                site = siteByIdMap.get(dto.getSiteId());
            }
            if (site != null) {
                dto.setSiteCode(site.getCode());
                dto.setSiteId(site.getId());
            }

            // Resolve Warehouse
            WarehouseDTO warehouse = null;
            if (StringUtils.isNotBlank(dto.getWarehouseCode())) {
                warehouse = warehouseByCodeMap.get(dto.getWarehouseCode());
            }
            if (warehouse == null && dto.getWarehouseId() != null) {
                warehouse = warehouseByIdMap.get(dto.getWarehouseId());
            }
            if (warehouse != null) {
                dto.setWarehouseCode(warehouse.getCode());
                dto.setWarehouseId(warehouse.getId());
            }
        }
    }

    public void resolveGrTransactions(RequestContext context, Collection<GrTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = new HashSet<>();
        Set<Long> itemIds = new HashSet<>();
        Set<String> siteCodes = new HashSet<>();
        Set<Long> siteIds = new HashSet<>();
        Set<String> warehouseCodes = new HashSet<>();
        Set<Long> warehouseIds = new HashSet<>();

        for (GrTransactionDTO dto : dtos) {
            if (StringUtils.isNotBlank(dto.getItemCode())) itemCodes.add(dto.getItemCode());
            if (dto.getItemId() != null) itemIds.add(dto.getItemId());

            if (StringUtils.isNotBlank(dto.getSiteCode())) siteCodes.add(dto.getSiteCode());
            if (dto.getSiteId() != null) siteIds.add(dto.getSiteId());

            if (StringUtils.isNotBlank(dto.getWarehouseCode())) warehouseCodes.add(dto.getWarehouseCode());
            if (dto.getWarehouseId() != null) warehouseIds.add(dto.getWarehouseId());
        }

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        Map<String, SiteDTO> siteByCodeMap = siteCodes.isEmpty() ? Map.of() : siteClient.getMapByCodes(context, siteCodes);
        Map<Long, SiteDTO> siteByIdMap = siteIds.isEmpty() ? Map.of() : siteClient.getMapByIds(context, siteIds);

        Map<String, WarehouseDTO> warehouseByCodeMap = warehouseCodes.isEmpty() ? Map.of() : warehouseClient.getMapByCodes(context, warehouseCodes);
        Map<Long, WarehouseDTO> warehouseByIdMap = warehouseIds.isEmpty() ? Map.of() : warehouseClient.getMapByIds(context, warehouseIds);

        for (GrTransactionDTO dto : dtos) {
            // Resolve Item
            ItemDTO item = null;
            if (StringUtils.isNotBlank(dto.getItemCode())) {
                item = itemByCodeMap.get(dto.getItemCode());
            }
            if (item == null && dto.getItemId() != null) {
                item = itemByIdMap.get(dto.getItemId());
            }
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }

            // Resolve Site
            SiteDTO site = null;
            if (StringUtils.isNotBlank(dto.getSiteCode())) {
                site = siteByCodeMap.get(dto.getSiteCode());
            }
            if (site == null && dto.getSiteId() != null) {
                site = siteByIdMap.get(dto.getSiteId());
            }
            if (site != null) {
                dto.setSiteCode(site.getCode());
                dto.setSiteId(site.getId());
            }

            // Resolve Warehouse
            WarehouseDTO warehouse = null;
            if (StringUtils.isNotBlank(dto.getWarehouseCode())) {
                warehouse = warehouseByCodeMap.get(dto.getWarehouseCode());
            }
            if (warehouse == null && dto.getWarehouseId() != null) {
                warehouse = warehouseByIdMap.get(dto.getWarehouseId());
            }
            if (warehouse != null) {
                dto.setWarehouseCode(warehouse.getCode());
                dto.setWarehouseId(warehouse.getId());
            }
        }
    }

    public void resolvePriceListTransactions(RequestContext context, Collection<PrTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = dtos.stream().map(PrTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(PrTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        for (PrTransactionDTO dto : dtos) {
            ItemDTO item = null;
            if (StringUtils.isNotBlank(dto.getItemCode())) {
                item = itemByCodeMap.get(dto.getItemCode());
            }
            if (item == null && dto.getItemId() != null) {
                item = itemByIdMap.get(dto.getItemId());
            }
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }
        }
    }

    public void resolvePriceListTransactionDTOs(RequestContext context, Collection<PriceListTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = dtos.stream().map(PriceListTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(PriceListTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        for (PriceListTransactionDTO dto : dtos) {
            ItemDTO item = null;
            if (StringUtils.isNotBlank(dto.getItemCode())) {
                item = itemByCodeMap.get(dto.getItemCode());
            }
            if (item == null && dto.getItemId() != null) {
                item = itemByIdMap.get(dto.getItemId());
            }
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }
        }
    }

    public void resolveQuotationDetails(RequestContext context, Collection<QuotationDetailDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = dtos.stream().map(QuotationDetailDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(QuotationDetailDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        for (QuotationDetailDTO dto : dtos) {
            ItemDTO item = null;
            if (StringUtils.isNotBlank(dto.getItemCode())) {
                item = itemByCodeMap.get(dto.getItemCode());
            }
            if (item == null && dto.getItemId() != null) {
                item = itemByIdMap.get(dto.getItemId());
            }
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }
        }
    }

    public void resolveItemPriceBanks(RequestContext context, Collection<ItemPriceBankDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = dtos.stream().map(ItemPriceBankDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(ItemPriceBankDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        for (ItemPriceBankDTO dto : dtos) {
            ItemDTO item = null;
            if (StringUtils.isNotBlank(dto.getItemCode())) {
                item = itemByCodeMap.get(dto.getItemCode());
            }
            if (item == null && dto.getItemId() != null) {
                item = itemByIdMap.get(dto.getItemId());
            }
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
            }
        }
    }

    public void resolvePriceListChecks(RequestContext context, Collection<PriceListCheckDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<Long> itemIds = dtos.stream().map(PriceListCheckDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, ItemDTO> itemMap = getItemsMapByIds(context, itemIds);
        for (PriceListCheckDTO dto : dtos) {
            if (dto.getItemId() != null) {
                ItemDTO item = itemMap.get(dto.getItemId());
                if (item != null) dto.setItemCode(item.getCode());
            }
        }
    }

    public Set<Long> resolveItemIdsByCodes(RequestContext context, Collection<String> codes) {
        if (CollectionUtils.isEmpty(codes)) return Collections.emptySet();
        return itemClient.getMapByCodes(context, new HashSet<>(codes)).values().stream()
                .map(ItemDTO::getId)
                .collect(Collectors.toSet());
    }

    public Map<String, ItemDTO> getItemsMapByCodes(RequestContext context, Collection<String> codes) {
        if (CollectionUtils.isEmpty(codes)) return Collections.emptyMap();
        return itemClient.getMapByCodes(context, new HashSet<>(codes));
    }

    public Set<Long> resolveSiteIdsByCodes(RequestContext context, Collection<String> codes) {
        if (CollectionUtils.isEmpty(codes)) return Collections.emptySet();
        return siteClient.getMapByCodes(context, new HashSet<>(codes)).values().stream()
                .map(SiteDTO::getId)
                .collect(Collectors.toSet());
    }

    public Set<Long> resolveWarehouseIdsByCodes(RequestContext context, Collection<String> codes) {
        if (CollectionUtils.isEmpty(codes)) return Collections.emptySet();
        return warehouseClient.getMapByCodes(context, new HashSet<>(codes)).values().stream()
                .map(WarehouseDTO::getId)
                .collect(Collectors.toSet());
    }

    public Map<Long, ItemDTO> getItemsMapByIds(RequestContext context, Collection<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) return Collections.emptyMap();
        return itemClient.getMapByIds(context, new HashSet<>(ids));
    }

    public Map<Long, SiteDTO> getSitesMapByIds(RequestContext context, Collection<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) return Collections.emptyMap();
        return siteClient.getMapByIds(context, new HashSet<>(ids));
    }

    public Map<Long, WarehouseDTO> getWarehousesMapByIds(RequestContext context, Collection<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) return Collections.emptyMap();
        return warehouseClient.getMapByIds(context, new HashSet<>(ids));
    }

    public void resolvePoOpenSupplies(RequestContext context, Collection<PoOpenSupplyDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<Long> itemIds = dtos.stream().map(PoOpenSupplyDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> siteIds = dtos.stream().map(PoOpenSupplyDTO::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> warehouseIds = dtos.stream().map(PoOpenSupplyDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = getItemsMapByIds(context, itemIds);
        Map<Long, SiteDTO> siteMap = getSitesMapByIds(context, siteIds);
        Map<Long, WarehouseDTO> warehouseMap = getWarehousesMapByIds(context, warehouseIds);

        for (PoOpenSupplyDTO dto : dtos) {
            if (dto.getItemId() != null) {
                ItemDTO item = itemMap.get(dto.getItemId());
                if (item != null) dto.setItemCode(item.getCode());
            }
            if (dto.getSiteId() != null) {
                SiteDTO site = siteMap.get(dto.getSiteId());
                if (site != null) dto.setSiteCode(site.getCode());
            }
            if (dto.getWarehouseId() != null) {
                WarehouseDTO wh = warehouseMap.get(dto.getWarehouseId());
                if (wh != null) dto.setWarehouseCode(wh.getCode());
            }
        }
    }

    public void resolveExecutePurchaseReportRows(RequestContext context, Collection<ExecutePurchaseReportRowDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<Long> itemIds = dtos.stream().map(ExecutePurchaseReportRowDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> warehouseIds = dtos.stream().map(ExecutePurchaseReportRowDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = getItemsMapByIds(context, itemIds);
        Map<Long, WarehouseDTO> warehouseMap = getWarehousesMapByIds(context, warehouseIds);

        for (ExecutePurchaseReportRowDTO dto : dtos) {
            if (dto.getItemId() != null) {
                ItemDTO item = itemMap.get(dto.getItemId());
                if (item != null) dto.setItemCode(item.getCode());
            }
            if (dto.getWarehouseId() != null) {
                WarehouseDTO wh = warehouseMap.get(dto.getWarehouseId());
                if (wh != null) dto.setWarehouseCode(wh.getCode());
            }
        }
    }

    public void resolveHistoryOrderReportRows(RequestContext context, Collection<HistoryOrderReportRowDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<Long> itemIds = dtos.stream().map(HistoryOrderReportRowDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> warehouseIds = dtos.stream().map(HistoryOrderReportRowDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = getItemsMapByIds(context, itemIds);
        Map<Long, WarehouseDTO> warehouseMap = getWarehousesMapByIds(context, warehouseIds);

        for (HistoryOrderReportRowDTO dto : dtos) {
            if (dto.getItemId() != null) {
                ItemDTO item = itemMap.get(dto.getItemId());
                if (item != null) dto.setItemCode(item.getCode());
            }
            if (dto.getWarehouseId() != null) {
                WarehouseDTO wh = warehouseMap.get(dto.getWarehouseId());
                if (wh != null) dto.setWarehouseCode(wh.getCode());
            }
        }
    }

    public void resolvePrTransactionsForSave(RequestContext context, Collection<PrTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<String> itemCodes = dtos.stream().map(PrTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(PrTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> siteCodes = dtos.stream().map(PrTransactionDTO::getSiteCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> siteIds = dtos.stream().map(PrTransactionDTO::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> whCodes = dtos.stream().map(PrTransactionDTO::getWarehouseCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> whIds = dtos.stream().map(PrTransactionDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemById = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);
        Map<String, SiteDTO> siteByCode = siteCodes.isEmpty() ? Map.of() : siteClient.getMapByCodes(context, siteCodes);
        Map<Long, SiteDTO> siteById = siteIds.isEmpty() ? Map.of() : siteClient.getMapByIds(context, siteIds);
        Map<String, WarehouseDTO> whByCode = whCodes.isEmpty() ? Map.of() : warehouseClient.getMapByCodes(context, whCodes);
        Map<Long, WarehouseDTO> whById = whIds.isEmpty() ? Map.of() : warehouseClient.getMapByIds(context, whIds);

        for (PrTransactionDTO dto : dtos) {
            ItemDTO item = StringUtils.isNotBlank(dto.getItemCode()) ? itemByCode.get(dto.getItemCode()) : null;
            if (item == null && dto.getItemId() != null) item = itemById.get(dto.getItemId());
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }
            SiteDTO site = StringUtils.isNotBlank(dto.getSiteCode()) ? siteByCode.get(dto.getSiteCode()) : null;
            if (site == null && dto.getSiteId() != null) site = siteById.get(dto.getSiteId());
            if (site != null) {
                dto.setSiteCode(site.getCode());
                dto.setSiteId(site.getId());
            }
            WarehouseDTO wh = StringUtils.isNotBlank(dto.getWarehouseCode()) ? whByCode.get(dto.getWarehouseCode()) : null;
            if (wh == null && dto.getWarehouseId() != null) wh = whById.get(dto.getWarehouseId());
            if (wh != null) {
                dto.setWarehouseCode(wh.getCode());
                dto.setWarehouseId(wh.getId());
            }
        }
    }

    public void resolvePoTransactionsForSave(RequestContext context, Collection<PoTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<String> itemCodes = dtos.stream().map(PoTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(PoTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> siteCodes = dtos.stream().map(PoTransactionDTO::getSiteCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> siteIds = dtos.stream().map(PoTransactionDTO::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> whCodes = dtos.stream().map(PoTransactionDTO::getWarehouseCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> whIds = dtos.stream().map(PoTransactionDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemById = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);
        Map<String, SiteDTO> siteByCode = siteCodes.isEmpty() ? Map.of() : siteClient.getMapByCodes(context, siteCodes);
        Map<Long, SiteDTO> siteById = siteIds.isEmpty() ? Map.of() : siteClient.getMapByIds(context, siteIds);
        Map<String, WarehouseDTO> whByCode = whCodes.isEmpty() ? Map.of() : warehouseClient.getMapByCodes(context, whCodes);
        Map<Long, WarehouseDTO> whById = whIds.isEmpty() ? Map.of() : warehouseClient.getMapByIds(context, whIds);

        for (PoTransactionDTO dto : dtos) {
            ItemDTO item = StringUtils.isNotBlank(dto.getItemCode()) ? itemByCode.get(dto.getItemCode()) : null;
            if (item == null && dto.getItemId() != null) item = itemById.get(dto.getItemId());
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }
            SiteDTO site = StringUtils.isNotBlank(dto.getSiteCode()) ? siteByCode.get(dto.getSiteCode()) : null;
            if (site == null && dto.getSiteId() != null) site = siteById.get(dto.getSiteId());
            if (site != null) {
                dto.setSiteCode(site.getCode());
                dto.setSiteId(site.getId());
            }
            WarehouseDTO wh = StringUtils.isNotBlank(dto.getWarehouseCode()) ? whByCode.get(dto.getWarehouseCode()) : null;
            if (wh == null && dto.getWarehouseId() != null) wh = whById.get(dto.getWarehouseId());
            if (wh != null) {
                dto.setWarehouseCode(wh.getCode());
                dto.setWarehouseId(wh.getId());
            }
        }
    }

    public void resolveGrTransactionsForSave(RequestContext context, Collection<GrTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<String> itemCodes = dtos.stream().map(GrTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(GrTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> siteCodes = dtos.stream().map(GrTransactionDTO::getSiteCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> siteIds = dtos.stream().map(GrTransactionDTO::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> whCodes = dtos.stream().map(GrTransactionDTO::getWarehouseCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> whIds = dtos.stream().map(GrTransactionDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemById = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);
        Map<String, SiteDTO> siteByCode = siteCodes.isEmpty() ? Map.of() : siteClient.getMapByCodes(context, siteCodes);
        Map<Long, SiteDTO> siteById = siteIds.isEmpty() ? Map.of() : siteClient.getMapByIds(context, siteIds);
        Map<String, WarehouseDTO> whByCode = whCodes.isEmpty() ? Map.of() : warehouseClient.getMapByCodes(context, whCodes);
        Map<Long, WarehouseDTO> whById = whIds.isEmpty() ? Map.of() : warehouseClient.getMapByIds(context, whIds);

        for (GrTransactionDTO dto : dtos) {
            ItemDTO item = StringUtils.isNotBlank(dto.getItemCode()) ? itemByCode.get(dto.getItemCode()) : null;
            if (item == null && dto.getItemId() != null) item = itemById.get(dto.getItemId());
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }
            SiteDTO site = StringUtils.isNotBlank(dto.getSiteCode()) ? siteByCode.get(dto.getSiteCode()) : null;
            if (site == null && dto.getSiteId() != null) site = siteById.get(dto.getSiteId());
            if (site != null) {
                dto.setSiteCode(site.getCode());
                dto.setSiteId(site.getId());
            }
            WarehouseDTO wh = StringUtils.isNotBlank(dto.getWarehouseCode()) ? whByCode.get(dto.getWarehouseCode()) : null;
            if (wh == null && dto.getWarehouseId() != null) wh = whById.get(dto.getWarehouseId());
            if (wh != null) {
                dto.setWarehouseCode(wh.getCode());
                dto.setWarehouseId(wh.getId());
            }
        }
    }

    public void resolvePriceListTransactionsForSave(RequestContext context, Collection<PriceListTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<String> itemCodes = dtos.stream().map(PriceListTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(PriceListTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemById = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        for (PriceListTransactionDTO dto : dtos) {
            ItemDTO item = StringUtils.isNotBlank(dto.getItemCode()) ? itemByCode.get(dto.getItemCode()) : null;
            if (item == null && dto.getItemId() != null) item = itemById.get(dto.getItemId());
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
                dto.setItemName(item.getName());
            }
        }
    }

    public void resolveQuotationDetailsForSave(RequestContext context, Collection<QuotationDetailDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<String> itemCodes = dtos.stream().map(QuotationDetailDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(QuotationDetailDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : itemClient.getMapByCodes(context, itemCodes);
        Map<Long, ItemDTO> itemById = itemIds.isEmpty() ? Map.of() : itemClient.getMapByIds(context, itemIds);

        for (QuotationDetailDTO dto : dtos) {
            ItemDTO item = StringUtils.isNotBlank(dto.getItemCode()) ? itemByCode.get(dto.getItemCode()) : null;
            if (item == null && dto.getItemId() != null) item = itemById.get(dto.getItemId());
            if (item != null) {
                dto.setItemCode(item.getCode());
                dto.setItemId(item.getId());
            }
        }
    }
}
