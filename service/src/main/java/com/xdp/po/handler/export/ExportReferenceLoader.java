package com.xdp.po.handler.export;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.shared.EmployeeSharedService;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.dto.DeliveryTermsDTO;
import com.xdp.po.dto.PurGroupDTO;
import com.xdp.po.dto.PurOrgDTO;
import com.xdp.po.dto.PurTypeDTO;
import com.xdp.po.service.DeliveryTermsService;
import com.xdp.po.service.PurGroupService;
import com.xdp.po.service.PurOrgService;
import com.xdp.po.service.PurTypeService;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.external.ExecuteErpMdService;
import com.xdp.po.utils.IdCollector;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import com.xdp.scm_inv.sdk.dto.erp.TaxDTO;
import com.xdp.scm_inv.sdk.dto.erp.TermDTO;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.user.share.UserService;
import jakarta.annotation.PreDestroy;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

@Service
@Slf4j
@FieldDefaults(level = AccessLevel.PUBLIC)
public class ExportReferenceLoader {

    @Autowired
    ItemClient itemClient;

    @Autowired
    WarehouseClient warehouseClient;

    @Autowired
    SiteClient siteClient;

    @Autowired
    SharedItemWarehouseAPI sharedItemWarehouseAPI;

    @Autowired
    PurTypeService purTypeService;

    @Autowired
    PurGroupService purGroupService;

    @Autowired
    PurOrgService purOrgService;

    @Autowired
    ExecuteCrmMdService executeCrmMdService;

    @Autowired
    ExecuteErpMdService executeErpMdService;

    @Autowired
    DeliveryTermsService deliveryTermsService;

    @Autowired
    OrgSharedService orgSharedService;

    @Autowired
    EmployeeSharedService employeeSharedService;

    @Autowired
    UnitSharedService unitSharedService;

    @Autowired
    UserService userService;

    @Autowired
    @Qualifier("ioPool")
    ExecutorService IO_POOL;

    @Autowired
    @Qualifier("cpuPool")
    ExecutorService CPU_POOL;

    @PreDestroy
    public void shutdownPools() {
        log.info("---> Shutting down common thread pools ---> AbstractImportHandler()");
        IO_POOL.shutdown();
        CPU_POOL.shutdown();
    }

    public CompletableFuture<Map<String, UnitInfo>> loadUnitInfoMap(
            RequestContext context
    ) {
        return CompletableFuture.supplyAsync(
                () -> unitSharedService.getUnitByCompany(context.getCompanyId()),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Unit Info", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<Long, ItemDTO>> loadItemMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        Set<Long> itemIds = new HashSet<>(idCollector.getItemIds());

        return CompletableFuture.supplyAsync(
                () -> itemClient.getMapByIds(context, itemIds),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Item", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<String, List<InfoExchangeDTO>>> loadInfoExchangeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(() -> {
            List<InfoExchangeDTO> infos =
                    sharedItemWarehouseAPI.getInfoExchanges(context, idCollector.getExchangeDTOs());

            if (ObjectUtils.isEmpty(infos)) {
                return Map.<String, List<InfoExchangeDTO>>of();
            }

            return infos.stream()
                    .collect(Collectors.groupingBy(item ->
                            StringUtils.buildMultiKey(
                                    item.getSiteId(),
                                    item.getWarehouseId(),
                                    item.getItemId()
                            )
                    ));
        }, IO_POOL).exceptionally(e -> {
            log.error("---> Error fetching Info Exchange", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<Long, WarehouseDTO>> loadWarehouseMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> warehouseClient.getMapByIds(
                        context,
                        idCollector.getWarehouseIds()
                ),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Warehouse", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<Long, SiteDTO>> loadSiteMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> siteClient.getMapByIds(
                        context,
                        idCollector.getSiteIds()
                ),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Site", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<String, PurTypeDTO>> loadPurTypeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> purTypeService.getMapByCodes(
                        context,
                        idCollector.getPurTypeCodes()
                ),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Pur Type", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<Long, PurGroupDTO>> loadPurGroupMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> purGroupService.getMapByIds(context, idCollector.getPurGroupIds()),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Pur Group: ", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<Long, PurOrgDTO>> loadPurOrgMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> purOrgService.getMapByIds(context, idCollector.getPurOrgIds()),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Pur Org: ", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<String, VendorDTO>> loadVendorMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> executeCrmMdService.getVendorByMap(context, idCollector.getSupplierCodes()),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Vendor: ", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<String, TaxDTO>> loadTaxMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> executeErpMdService.getTaxByMap(context, idCollector.getTaxCodes()),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Tax: ", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<String, TermDTO>> loadTermMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> executeErpMdService.getTermByMap(context, idCollector.getTermCodes()),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Term: ", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<String, DeliveryTermsDTO>> loadDeliveryTermsMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(
                () -> deliveryTermsService.getMapByCodes(context, idCollector.getDeliveryTermCodes()),
                IO_POOL
        ).exceptionally(e -> {
            log.error("---> Error fetching Delivery Terms: ", e);
            return Map.of();
        });
    }

    public CompletableFuture<Map<Long, Map<String, Object>>> loadOrgInfoMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return orgSharedService.getOrgInfos(
                        context.getCompanyId(),
                        context.getRequester(),
                        new HashSet<>(idCollector.getOrgIds())
                );
            } catch (Exception e) {
                log.error("---> Error fetching Org: ", e);
                return Map.of();
            }
        }, IO_POOL);
    }

    public CompletableFuture<Map<Long, Map<String, Object>>> loadEmployeeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return employeeSharedService.getEmpInfos(
                        context.getCompanyId(),
                        context.getRequester(),
                        new HashSet<>(idCollector.getEmpIds())
                );
            } catch (Exception e) {
                log.error("---> Error fetching Org: ", e);
                return Map.of();
            }
        }, IO_POOL);
    }

    /*public CompletableFuture<Map<String, Map<String, Object>>> loadUserInfoMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return userService.getUserInfo(context.getCompanyId(), idCollector.getUserIds());
            } catch (Exception e) {
                log.error("---> Error fetching User Info: ", e);
                return Map.of();
            }
        }, IO_POOL);
    }*/

    /*public CompletableFuture<Map<Long, Map<String, Object>>> loadCompanyMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return userService.getCompanies(context.getCompanyId(), idCollector.getCompanyIds());
            } catch (Exception e) {
                log.error("---> Error fetching Company Info: ", e);
                return Map.of();
            }
        }, IO_POOL);
    }*/

}
