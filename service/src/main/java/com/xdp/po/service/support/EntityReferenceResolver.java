package com.xdp.po.service.support;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.SiteDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.po.dto.*;
import com.xdp.po.utils.DuplicateItemStorageValidator;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.scm_po.sdk.dto.PoOpenSupplyDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Chuẩn hóa tham chiếu Item/Site/Warehouse giữa API và database bằng MD SDK qua MdPoCatalog.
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

    private final MdPoCatalog mdCatalog;

    /**
     * Chuẩn hóa ba cặp code/ID trên search DTO trước khi gọi repository.
     */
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
        if (StringUtils.isBlank(siteCode) || "#".equals(siteCode)) return -1L;
        SiteDTO site = safeMap(mdCatalog.sitesByCodes(context, Set.of(siteCode))).get(siteCode);
        return site == null ? -1L : site.getId();
    }

    public Long resolveItemId(RequestContext context, String itemCode) {
        if (StringUtils.isBlank(itemCode) || "#".equals(itemCode)) return -1L;
        ItemDTO item = safeMap(mdCatalog.itemsByCodes(context, Set.of(itemCode))).get(itemCode);
        return item == null ? -1L : item.getId();
    }

    public Long resolveWarehouseId(RequestContext context, String warehouseCode) {
        if (StringUtils.isBlank(warehouseCode) || "#".equals(warehouseCode)) return -1L;
        WarehouseDTO warehouse = safeMap(mdCatalog.warehousesByCodes(context, Set.of(warehouseCode))).get(warehouseCode);
        return warehouse == null ? -1L : warehouse.getId();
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

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, itemIds));

        Map<String, SiteDTO> siteByCodeMap = siteCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByCodes(context, siteCodes));
        Map<Long, SiteDTO> siteByIdMap = siteIds.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByIds(context, siteIds));

        Map<String, WarehouseDTO> warehouseByCodeMap = warehouseCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByCodes(context, warehouseCodes));
        Map<Long, WarehouseDTO> warehouseByIdMap = warehouseIds.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByIds(context, warehouseIds));

        // Mỗi Item chỉ tạo một bản response, giữ nguyên dữ liệu gốc khi chuẩn hóa phiên bản HSD.
        Map<Long, ItemDTO> itemResponseMap = new HashMap<>();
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
                // itemType lấy từ CategoryInfo của MD; goodsTypeCode chỉ là mã category.
                dto.setItemType(item.getItemType());
                dto.setGoodsGroupCode(item.getGoodsGroupCode());
                if (StringUtils.isBlank(dto.getUnitBase())) {
                    dto.setUnitBase(item.getUnit());
                }
                ItemDTO itemResponse = itemResponseMap.get(item.getId());
                if (itemResponse == null) {
                    itemResponse = new ItemDTO();
                    BeanUtils.copyProperties(item, itemResponse);
                    itemResponse.setExpiryPolicyVersion(item.getExpiryPolicyVersion() == null ? 1L : item.getExpiryPolicyVersion());
                    itemResponseMap.put(item.getId(), itemResponse);
                }
                dto.setItemOrigin(itemResponse);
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
                dto.setSiteName(site.getName());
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
                dto.setWarehouseName(warehouse.getName());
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

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, itemIds));

        Map<String, SiteDTO> siteByCodeMap = siteCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByCodes(context, siteCodes));
        Map<Long, SiteDTO> siteByIdMap = siteIds.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByIds(context, siteIds));

        Map<String, WarehouseDTO> warehouseByCodeMap = warehouseCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByCodes(context, warehouseCodes));
        Map<Long, WarehouseDTO> warehouseByIdMap = warehouseIds.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByIds(context, warehouseIds));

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

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, itemIds));

        Map<String, SiteDTO> siteByCodeMap = siteCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByCodes(context, siteCodes));
        Map<Long, SiteDTO> siteByIdMap = siteIds.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByIds(context, siteIds));

        Map<String, WarehouseDTO> warehouseByCodeMap = warehouseCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByCodes(context, warehouseCodes));
        Map<Long, WarehouseDTO> warehouseByIdMap = warehouseIds.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByIds(context, warehouseIds));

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
                dto.setSiteName(site.getName());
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
                dto.setWarehouseName(warehouse.getName());
            }
        }
    }

    public void resolvePriceListTransactions(RequestContext context, Collection<PrTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;

        Set<String> itemCodes = dtos.stream().map(PrTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
        Set<Long> itemIds = dtos.stream().map(PrTransactionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, itemIds));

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

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, itemIds));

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

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, itemIds));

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

        Map<String, ItemDTO> itemByCodeMap = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
        Map<Long, ItemDTO> itemByIdMap = itemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, itemIds));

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
        return safeMap(mdCatalog.itemsByCodes(context, new HashSet<>(codes))).values().stream()
                .map(ItemDTO::getId)
                .collect(Collectors.toSet());
    }

    public Map<String, ItemDTO> getItemsMapByCodes(RequestContext context, Collection<String> codes) {
        if (CollectionUtils.isEmpty(codes)) return Collections.emptyMap();
        return safeMap(mdCatalog.itemsByCodes(context, new HashSet<>(codes)));
    }

    public Set<Long> resolveSiteIdsByCodes(RequestContext context, Collection<String> codes) {
        if (CollectionUtils.isEmpty(codes)) return Collections.emptySet();
        return safeMap(mdCatalog.sitesByCodes(context, new HashSet<>(codes))).values().stream()
                .map(SiteDTO::getId)
                .collect(Collectors.toSet());
    }

    public Set<Long> resolveWarehouseIdsByCodes(RequestContext context, Collection<String> codes) {
        if (CollectionUtils.isEmpty(codes)) return Collections.emptySet();
        return safeMap(mdCatalog.warehousesByCodes(context, new HashSet<>(codes))).values().stream()
                .map(WarehouseDTO::getId)
                .collect(Collectors.toSet());
    }

    public Map<Long, ItemDTO> getItemsMapByIds(RequestContext context, Collection<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) return Collections.emptyMap();
        return safeMap(mdCatalog.itemsByIds(context, new HashSet<>(ids)));
    }

    public Map<Long, SiteDTO> getSitesMapByIds(RequestContext context, Collection<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) return Collections.emptyMap();
        return safeMap(mdCatalog.sitesByIds(context, new HashSet<>(ids)));
    }

    public Map<Long, WarehouseDTO> getWarehousesMapByIds(RequestContext context, Collection<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) return Collections.emptyMap();
        return safeMap(mdCatalog.warehousesByIds(context, new HashSet<>(ids)));
    }

    public void resolvePrOpenRequisitions(RequestContext context, Collection<com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        Set<Long> itemIds = dtos.stream().map(com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> siteIds = dtos.stream().map(com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> warehouseIds = dtos.stream().map(com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, ItemDTO> itemMap = getItemsMapByIds(context, itemIds);
        Map<Long, SiteDTO> siteMap = getSitesMapByIds(context, siteIds);
        Map<Long, WarehouseDTO> warehouseMap = getWarehousesMapByIds(context, warehouseIds);

        for (com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO dto : dtos) {
            ItemDTO item = dto.getItemId() == null ? null : itemMap.get(dto.getItemId());
            if (item != null) dto.setItemCode(item.getCode());
            SiteDTO site = dto.getSiteId() == null ? null : siteMap.get(dto.getSiteId());
            if (site != null) dto.setSiteCode(site.getCode());
            WarehouseDTO wh = dto.getWarehouseId() == null ? null : warehouseMap.get(dto.getWarehouseId());
            if (wh != null) dto.setWarehouseCode(wh.getCode());
        }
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
        long start = System.currentTimeMillis();
        log.info("[resolvePrTransactionsForSave] START resolving for {} DTOs", dtos.size());
        try {
            Set<String> itemCodes = dtos.stream().map(PrTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
            Set<String> siteCodes = dtos.stream().map(PrTransactionDTO::getSiteCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
            Set<String> whCodes = dtos.stream().map(PrTransactionDTO::getWarehouseCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());

            long tItem = System.currentTimeMillis();
            Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
            Set<Long> remainingItemIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getItemCode()) || !itemByCode.containsKey(dto.getItemCode()))
                    .map(PrTransactionDTO::getItemId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, ItemDTO> itemById = remainingItemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, remainingItemIds));
            long itemTime = System.currentTimeMillis() - tItem;

            long tSite = System.currentTimeMillis();
            Map<String, SiteDTO> siteByCode = siteCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByCodes(context, siteCodes));
            Set<Long> remainingSiteIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getSiteCode()) || !siteByCode.containsKey(dto.getSiteCode()))
                    .map(PrTransactionDTO::getSiteId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, SiteDTO> siteById = remainingSiteIds.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByIds(context, remainingSiteIds));
            long siteTime = System.currentTimeMillis() - tSite;

            long tWh = System.currentTimeMillis();
            Map<String, WarehouseDTO> whByCode = whCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByCodes(context, whCodes));
            Set<Long> remainingWhIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getWarehouseCode()) || !whByCode.containsKey(dto.getWarehouseCode()))
                    .map(PrTransactionDTO::getWarehouseId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, WarehouseDTO> whById = remainingWhIds.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByIds(context, remainingWhIds));
            long whTime = System.currentTimeMillis() - tWh;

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
            log.info("[resolvePrTransactionsForSave] FINISHED in {}ms (Item: {}ms, Site: {}ms, WH: {}ms) [byCode: {}, byId: {}]",
                    System.currentTimeMillis() - start, itemTime, siteTime, whTime, itemByCode.size(), itemById.size());
        } catch (Exception e) {
            log.error("[resolvePrTransactionsForSave] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    public void resolvePoTransactionsForSave(RequestContext context, Collection<PoTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        long start = System.currentTimeMillis();
        log.info("[resolvePoTransactionsForSave] START resolving for {} DTOs", dtos.size());
        try {
            Set<String> itemCodes = dtos.stream().map(PoTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
            Set<String> siteCodes = dtos.stream().map(PoTransactionDTO::getSiteCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
            Set<String> whCodes = dtos.stream().map(PoTransactionDTO::getWarehouseCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());

            long tItem = System.currentTimeMillis();
            Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
            Set<Long> remainingItemIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getItemCode()) || !itemByCode.containsKey(dto.getItemCode()))
                    .map(PoTransactionDTO::getItemId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, ItemDTO> itemById = remainingItemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, remainingItemIds));
            long itemTime = System.currentTimeMillis() - tItem;

            long tSite = System.currentTimeMillis();
            Map<String, SiteDTO> siteByCode = siteCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByCodes(context, siteCodes));
            Set<Long> remainingSiteIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getSiteCode()) || !siteByCode.containsKey(dto.getSiteCode()))
                    .map(PoTransactionDTO::getSiteId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, SiteDTO> siteById = remainingSiteIds.isEmpty() ? Map.of() : safeMap(mdCatalog.sitesByIds(context, remainingSiteIds));
            long siteTime = System.currentTimeMillis() - tSite;

            long tWh = System.currentTimeMillis();
            Map<String, WarehouseDTO> whByCode = whCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByCodes(context, whCodes));
            Set<Long> remainingWhIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getWarehouseCode()) || !whByCode.containsKey(dto.getWarehouseCode()))
                    .map(PoTransactionDTO::getWarehouseId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, WarehouseDTO> whById = remainingWhIds.isEmpty() ? Map.of() : safeMap(mdCatalog.warehousesByIds(context, remainingWhIds));
            long whTime = System.currentTimeMillis() - tWh;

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
                    dto.setSiteName(site.getName());
                }
                WarehouseDTO wh = StringUtils.isNotBlank(dto.getWarehouseCode()) ? whByCode.get(dto.getWarehouseCode()) : null;
                if (wh == null && dto.getWarehouseId() != null) wh = whById.get(dto.getWarehouseId());
                if (wh != null) {
                    dto.setWarehouseCode(wh.getCode());
                    dto.setWarehouseId(wh.getId());
                    dto.setWarehouseName(wh.getName());
                }
            }
            log.info("[resolvePoTransactionsForSave] FINISHED in {}ms (Item: {}ms, Site: {}ms, WH: {}ms) [byCode: {}, byId: {}]",
                    System.currentTimeMillis() - start, itemTime, siteTime, whTime, itemByCode.size(), itemById.size());
        } catch (Exception e) {
            log.error("[resolvePoTransactionsForSave] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    public void resolveGrTransactionsForSave(RequestContext context, Collection<GrTransactionDTO> dtos) {
        resolveGrTransactionsForSave(context, dtos, new RefTransactionResponse<>());
    }

    /** Dùng lại map master đã nạp; chỉ lookup batch các mã/ID thực sự còn thiếu. */
    public void resolveGrTransactionsForSave(RequestContext context, Collection<GrTransactionDTO> dtos,
                                              RefTransactionResponse<GrTransactionDTO> refs) {
        if (CollectionUtils.isEmpty(dtos)) return;
        long start = System.currentTimeMillis();
        log.info("[resolveGrTransactionsForSave] START resolving for {} DTOs", dtos.size());
        try {
            Set<String> itemCodes = dtos.stream().map(GrTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
            Set<String> siteCodes = dtos.stream().map(GrTransactionDTO::getSiteCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());
            Set<String> whCodes = dtos.stream().map(GrTransactionDTO::getWarehouseCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());

            long tItem = System.currentTimeMillis();
            Map<String, ItemDTO> itemByCode = new HashMap<>(refs.getItemDTOMap());
            itemCodes.removeAll(itemByCode.keySet());
            if (!itemCodes.isEmpty()) itemByCode.putAll(safeMap(mdCatalog.itemsWithExchangesByCodes(context, itemCodes)));
            Map<Long, ItemDTO> itemById = itemByCode.values().stream()
                    .collect(Collectors.toMap(ItemDTO::getId, value -> value, (first, next) -> first));
            Set<Long> remainingItemIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getItemCode()) || !itemByCode.containsKey(dto.getItemCode()))
                    .map(GrTransactionDTO::getItemId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            remainingItemIds.removeAll(itemById.keySet());
            if (!remainingItemIds.isEmpty()) itemById.putAll(safeMap(mdCatalog.itemsWithExchangesByIds(context, remainingItemIds)));
            itemById.values().forEach(value -> itemByCode.putIfAbsent(value.getCode(), value));
            refs.setItemDTOMap(itemByCode);
            long itemTime = System.currentTimeMillis() - tItem;

            long tSite = System.currentTimeMillis();
            Map<String, SiteDTO> siteByCode = new HashMap<>(refs.getSiteDTOMap());
            siteCodes.removeAll(siteByCode.keySet());
            if (!siteCodes.isEmpty()) siteByCode.putAll(safeMap(mdCatalog.sitesByCodes(context, siteCodes)));
            Map<Long, SiteDTO> siteById = siteByCode.values().stream()
                    .collect(Collectors.toMap(SiteDTO::getId, value -> value, (first, next) -> first));
            Set<Long> remainingSiteIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getSiteCode()) || !siteByCode.containsKey(dto.getSiteCode()))
                    .map(GrTransactionDTO::getSiteId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            remainingSiteIds.removeAll(siteById.keySet());
            if (!remainingSiteIds.isEmpty()) siteById.putAll(safeMap(mdCatalog.sitesByIds(context, remainingSiteIds)));
            siteById.values().forEach(value -> siteByCode.putIfAbsent(value.getCode(), value));
            refs.setSiteDTOMap(siteByCode);
            long siteTime = System.currentTimeMillis() - tSite;

            long tWh = System.currentTimeMillis();
            Map<String, WarehouseDTO> whByCode = new HashMap<>(refs.getWarehouseDTOMap());
            whCodes.removeAll(whByCode.keySet());
            if (!whCodes.isEmpty()) whByCode.putAll(safeMap(mdCatalog.warehousesByCodes(context, whCodes)));
            Map<Long, WarehouseDTO> whById = whByCode.values().stream()
                    .collect(Collectors.toMap(WarehouseDTO::getId, value -> value, (first, next) -> first));
            Set<Long> remainingWhIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getWarehouseCode()) || !whByCode.containsKey(dto.getWarehouseCode()))
                    .map(GrTransactionDTO::getWarehouseId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            remainingWhIds.removeAll(whById.keySet());
            if (!remainingWhIds.isEmpty()) whById.putAll(safeMap(mdCatalog.warehousesByIds(context, remainingWhIds)));
            whById.values().forEach(value -> whByCode.putIfAbsent(value.getCode(), value));
            refs.setWarehouseDTOMap(whByCode);
            long whTime = System.currentTimeMillis() - tWh;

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
            log.info("[resolveGrTransactionsForSave] FINISHED in {}ms (Item: {}ms, Site: {}ms, WH: {}ms) [byCode: {}, byId: {}]",
                    System.currentTimeMillis() - start, itemTime, siteTime, whTime, itemByCode.size(), itemById.size());
        } catch (Exception e) {
            log.error("[resolveGrTransactionsForSave] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    public void resolvePriceListTransactionsForSave(RequestContext context, Collection<PriceListTransactionDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        long start = System.currentTimeMillis();
        log.info("[resolvePriceListTransactionsForSave] START resolving for {} DTOs", dtos.size());
        try {
            Set<String> itemCodes = dtos.stream().map(PriceListTransactionDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());

            long tItem = System.currentTimeMillis();
            Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
            Set<Long> remainingItemIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getItemCode()) || !itemByCode.containsKey(dto.getItemCode()))
                    .map(PriceListTransactionDTO::getItemId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, ItemDTO> itemById = remainingItemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, remainingItemIds));
            long itemTime = System.currentTimeMillis() - tItem;

            for (PriceListTransactionDTO dto : dtos) {
                ItemDTO item = StringUtils.isNotBlank(dto.getItemCode()) ? itemByCode.get(dto.getItemCode()) : null;
                if (item == null && dto.getItemId() != null) item = itemById.get(dto.getItemId());
                if (item != null) {
                    dto.setItemCode(item.getCode());
                    dto.setItemId(item.getId());
                    dto.setItemName(item.getName());
                }
            }
            log.info("[resolvePriceListTransactionsForSave] FINISHED in {}ms (Item: {}ms) [byCode: {}, byId: {}]",
                    System.currentTimeMillis() - start, itemTime, itemByCode.size(), itemById.size());
        } catch (Exception e) {
            log.error("[resolvePriceListTransactionsForSave] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    public void resolveQuotationDetailsForSave(RequestContext context, Collection<QuotationDetailDTO> dtos) {
        if (CollectionUtils.isEmpty(dtos)) return;
        long start = System.currentTimeMillis();
        log.info("[resolveQuotationDetailsForSave] START resolving for {} DTOs", dtos.size());
        try {
            Set<String> itemCodes = dtos.stream().map(QuotationDetailDTO::getItemCode).filter(StringUtils::isNotBlank).collect(Collectors.toSet());

            long tItem = System.currentTimeMillis();
            Map<String, ItemDTO> itemByCode = itemCodes.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByCodes(context, itemCodes));
            Set<Long> remainingItemIds = dtos.stream()
                    .filter(dto -> StringUtils.isBlank(dto.getItemCode()) || !itemByCode.containsKey(dto.getItemCode()))
                    .map(QuotationDetailDTO::getItemId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, ItemDTO> itemById = remainingItemIds.isEmpty() ? Map.of() : safeMap(mdCatalog.itemsByIds(context, remainingItemIds));
            long itemTime = System.currentTimeMillis() - tItem;

            for (QuotationDetailDTO dto : dtos) {
                ItemDTO item = StringUtils.isNotBlank(dto.getItemCode()) ? itemByCode.get(dto.getItemCode()) : null;
                if (item == null && dto.getItemId() != null) item = itemById.get(dto.getItemId());
                if (item != null) {
                    dto.setItemCode(item.getCode());
                    dto.setItemId(item.getId());
                }
            }
            log.info("[resolveQuotationDetailsForSave] FINISHED in {}ms (Item: {}ms) [byCode: {}, byId: {}]",
                    System.currentTimeMillis() - start, itemTime, itemByCode.size(), itemById.size());
        } catch (Exception e) {
            log.error("[resolveQuotationDetailsForSave] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    public DuplicateItemStorageValidator.CodeLookup resolveItemStorageCodes(
            RequestContext context, Set<Long> itemIds, Set<Long> siteIds, Set<Long> warehouseIds
    ) {
        try {
            return new DuplicateItemStorageValidator.CodeLookup(
                    CollectionUtils.isEmpty(itemIds) ? Map.of() : extractCodes(mdCatalog.itemsByIds(context, itemIds), ItemDTO::getCode),
                    CollectionUtils.isEmpty(siteIds) ? Map.of() : extractCodes(mdCatalog.sitesByIds(context, siteIds), SiteDTO::getCode),
                    CollectionUtils.isEmpty(warehouseIds) ? Map.of() : extractCodes(mdCatalog.warehousesByIds(context, warehouseIds), WarehouseDTO::getCode)
            );
        } catch (Exception e) {
            log.warn("[resolveItemStorageCodes] Fallback to IDs due to error: {}", e.getMessage());
            return DuplicateItemStorageValidator.CodeLookup.EMPTY;
        }
    }

    private static <T> Map<Long, String> extractCodes(Map<Long, T> source, java.util.function.Function<T, String> codeFn) {
        return safeMap(source).entrySet().stream()
                .filter(e -> e.getValue() != null && StringUtils.isNotBlank(codeFn.apply(e.getValue())))
                .collect(Collectors.toMap(Map.Entry::getKey, e -> codeFn.apply(e.getValue()), (a, b) -> a));
    }

    private static <K, V> Map<K, V> safeMap(Map<K, V> value) {
        return value == null ? Collections.emptyMap() : value;
    }
}
