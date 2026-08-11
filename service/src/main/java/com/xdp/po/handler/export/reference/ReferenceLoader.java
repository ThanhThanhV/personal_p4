package com.xdp.po.handler.export.reference;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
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
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.api.SharedSiteAPI;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.scm_inv.sdk.dto.erp.TaxDTO;
import com.xdp.scm_inv.sdk.dto.erp.TermDTO;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.user.share.UserService;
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
public class ReferenceLoader {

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
    SharedItemAPI sharedItemAPI;

    @Autowired
    SharedSiteAPI sharedSiteAPI;

    @Autowired
    SharedWarehouseAPI sharedWarehouseAPI;

    @Autowired
    @Qualifier("virtualIoPool")
    ExecutorService IO_POOL;

    public CompletableFuture<Map<String, UnitInfo>> loadUnitInfoMap(
            RequestContext context
    ) {
        return supply(context, "UNIT", () ->
                unitSharedService.getUnitByCompany(context.getCompanyId())
        );
    }

    public CompletableFuture<Map<String, ItemDTO>> loadItemMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        Set<String> codes = new HashSet<>(idCollector.getItemCodes());

        return supply(context, "ITEM", () ->
                com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        sharedItemAPI.getMapByCodes(context, codes))
        );
    }

    public CompletableFuture<Map<String, WarehouseDTO>> loadWarehouseMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return supply(context, "WAREHOUSE", () ->
                com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        sharedWarehouseAPI.getMapByCodes(context, idCollector.getWarehouseCodes()))
        );
    }

    public CompletableFuture<Map<String, SiteDTO>> loadSiteMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        return supply(context, "SITE", () ->
                com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        sharedSiteAPI.getMapByCodes(context, idCollector.getSiteCodes()))
        );
    }

    public CompletableFuture<Map<String, PurTypeDTO>> loadPurTypeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getPurTypeCodes().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "PUR_TYPE", () ->
                purTypeService.getMapByCodes(context, idCollector.getPurTypeCodes())
        );
    }

    public CompletableFuture<Map<Long, PurGroupDTO>> loadPurGroupMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getPurGroupIds().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "PUR_GROUP", () ->
                purGroupService.getMapByIds(context, idCollector.getPurGroupIds())
        );
    }

    public CompletableFuture<Map<Long, PurOrgDTO>> loadPurOrgMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getPurOrgIds().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "PUR_ORG", () ->
                purOrgService.getMapByIds(context, idCollector.getPurOrgIds())
        );
    }

    public CompletableFuture<Map<String, VendorDTO>> loadVendorMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getSupplierCodes().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "VENDOR", () ->
                executeCrmMdService.getVendorByMap(context, idCollector.getSupplierCodes())
        );
    }

    public CompletableFuture<Map<String, TaxDTO>> loadTaxMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getTaxCodes().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "TAX", () ->
                executeErpMdService.getTaxByMap(context, idCollector.getTaxCodes())
        );
    }

    public CompletableFuture<Map<String, TermDTO>> loadTermMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getTermCodes().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "TERM", () ->
                executeErpMdService.getTermByMap(context, idCollector.getTermCodes())
        );
    }

    public CompletableFuture<Map<String, DeliveryTermsDTO>> loadDeliveryTermsMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getDeliveryTermCodes().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "DELIVERY_TERM", () ->
                deliveryTermsService.getMapByCodes(
                        context,
                        idCollector.getDeliveryTermCodes()
                )
        );
    }

    public CompletableFuture<Map<Long, Map<String, Object>>> loadOrgInfoMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getOrgIds().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "ORG", () ->
                orgSharedService.getOrgInfos(
                        context.getCompanyId(),
                        context.getRequester(),
                        new HashSet<>(idCollector.getOrgIds())
                )
        );
    }

    public CompletableFuture<Map<Long, Map<String, Object>>> loadEmployeeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getEmpIds().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "EMPLOYEE", () ->
                employeeSharedService.getEmpInfos(
                        context.getCompanyId(),
                        context.getRequester(),
                        new HashSet<>(idCollector.getEmpIds())
                )
        );
    }

    public CompletableFuture<Map<String, List<InfoExchangeDTO>>> loadInfoExchangeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        if (idCollector.getExchangeDTOs().isEmpty()) return CompletableFuture.completedFuture(Map.of());
        return supplyOptional(context, "INFO_EXCHANGE", () -> {
            List<InfoExchangeDTO> infos =
                    sharedItemWarehouseAPI.getInfoExchanges(
                            context,
                            idCollector.getExchangeDTOs()
                    );

            if (ObjectUtils.isEmpty(infos)) {
                return Map.of();
            }

            return infos.stream()
                    .collect(Collectors.groupingBy(item ->
                            StringUtils.buildMultiKey(
                                    item.getSiteCode(),
                                    item.getWarehouseCode(),
                                    item.getItemCode()
                            )
                    ));
        });
    }

    public Map<String, List<InfoExchangeDTO>> getInfoExchangeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        List<InfoExchangeDTO> infos =
                sharedItemWarehouseAPI.getInfoExchanges(
                        context,
                        idCollector.getExchangeDTOs()
                );

        if (ObjectUtils.isEmpty(infos)) {
            return Map.of();
        }

        return infos.stream()
                .collect(Collectors.groupingBy(item ->
                        StringUtils.buildMultiKey(
                                item.getSiteCode(),
                                item.getWarehouseCode(),
                                item.getItemCode()
                        )
                ));
    }

    public Map<Long, Map<String, Object>> getOrgInfoMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        try {
            return orgSharedService.getOrgInfos(
                    context.getCompanyId(),
                    context.getRequester(),
                    new HashSet<>(idCollector.getOrgIds())
            );
        } catch (Exception e) {
            log.error("[EXPORT][ORG] load failed, ids={}", idCollector.getOrgIds(), e);
            return Map.of();
        }
    }

    public Map<Long, Map<String, Object>> getEmployeeMap(
            RequestContext context,
            IdCollector idCollector
    ) {
        try {
            return employeeSharedService.getEmpInfos(
                    context.getCompanyId(),
                    context.getRequester(),
                    new HashSet<>(idCollector.getEmpIds())
            );
        } catch (Exception e) {
            log.error("[EXPORT][EMPLOYEE] load failed, ids={}", idCollector.getEmpIds(), e);
            return Map.of();
        }
    }

    /**
     * CRITICAL reference – fail fast
     */
    private <T> CompletableFuture<T> supply(
            RequestContext context,
            String name,
            SupplierWithException<T> supplier
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                com.xdp.lib.tenant.TenantManager tenantManager = com.xdp.lib.utils.StaticContextAccessor.getBean(com.xdp.lib.tenant.TenantManager.class);
                tenantManager.setCurrentTenant(context.getCompanyId().toString());
            } catch (Exception e) {
                log.error("Failed to set tenant context for async thread: {}", e.getMessage());
            }
            long start = System.currentTimeMillis();
            try {
                T result = supplier.get();
                logResult(name, result, start);
                return result;
            } catch (Exception e) {
                log.error("Failed to load CRITICAL reference: {}", name, e);
                throw new BusinessException("LOAD_" + name + "_FAILED", e);
            }
        }, IO_POOL);
    }

    /**
     * OPTIONAL reference – log & fallback
     */
    private <T> CompletableFuture<T> supplyOptional(
            RequestContext context,
            String name,
            SupplierWithException<T> supplier
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                com.xdp.lib.tenant.TenantManager tenantManager = com.xdp.lib.utils.StaticContextAccessor.getBean(com.xdp.lib.tenant.TenantManager.class);
                tenantManager.setCurrentTenant(context.getCompanyId().toString());
            } catch (Exception e) {
                log.error("Failed to set tenant context for async thread: {}", e.getMessage());
            }
            long start = System.currentTimeMillis();
            try {
                T result = supplier.get();
                logResult(name, result, start);
                return result;
            } catch (Exception e) {
                log.warn("Optional reference [{}] unavailable – fallback empty", name, e);
                return emptyValue();
            }
        }, IO_POOL);
    }

    @SuppressWarnings("unchecked")
    private <T> T emptyValue() {
        return (T) Map.of();
    }

    private void logResult(String name, Object result, long start) {
        int size = -1;
        if (result instanceof Map) {
            size = ((Map<?, ?>) result).size();
        }
        log.info("Loaded [{}] size={} cost={}ms",
                name,
                size,
                System.currentTimeMillis() - start
        );
    }

    @FunctionalInterface
    private interface SupplierWithException<T> {
        T get() throws Exception;
    }

}
