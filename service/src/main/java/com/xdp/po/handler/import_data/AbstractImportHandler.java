package com.xdp.po.handler.import_data;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.import_data.dto.ImportErrors;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.service.external.ExecuteErpMdService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.DuplicateItemStorageValidator;
import com.xdp.po.utils.IdCollector;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.api.SharedSiteAPI;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.erp.CheckPeriodDTO;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;

@Slf4j
public abstract class AbstractImportHandler<
        H extends XDPBaseDTO,
        T extends BaseTransactionDTO
        > implements ImportHandler<H> {

    final SnowflakeId snowflakeId = SnowflakeId.getInstance();

    @Autowired
    protected SupportService supportService;

    @Autowired
    protected SiteClient siteClient;

    @Autowired
    protected WarehouseClient warehouseClient;

    @Autowired
    protected ItemClient itemClient;

    @Autowired
    protected SharedItemAPI sharedItemAPI;

    @Autowired
    protected SharedSiteAPI sharedSiteAPI;

    @Autowired
    protected SharedWarehouseAPI sharedWarehouseAPI;

    @Autowired
    protected UnitSharedService unitSharedService;

    @Autowired
    protected ExecuteErpMdService executeErpMdService;

    @Autowired
    @Qualifier("virtualIoPool")
    protected ExecutorService IO_POOL;

    public DataSource getDataSource(RequestContext context) {
        try {
            TenantManager tenantManager = StaticContextAccessor.getBean(TenantManager.class);
            tenantManager.setCurrentTenant(context.getCompanyId().toString());
            return tenantManager.getCurrentDataSource();
        } catch (Exception e) {
            log.error("---> AbstractImportHandler.getDataSource() ---> Error: {}", e.getMessage(), e);
        }
        return null;
    }

    public RefTransactionResponse<T> initData(RequestContext context, List<H> headers) {
        // 1. Lay du lieu
        IdCollector idCollector = collectAllIds(headers);

        // 2. Query song song
        RefTransactionResponse<T> response = loadReferences(context, idCollector);

        // Import uu tien code: resolve ID truoc khi doi chieu chung tu nguon theo ID.
        resolveReferenceIds(headers, response);

        // 3. Bo sung lay du lieu mo rong (ItemWarehouse, LotTransaction,...)
        enrichReferences(context, headers, idCollector, response);

        return response;
    }

    private void resolveReferenceIds(List<H> headers, RefTransactionResponse<T> response) {
        Map<String, ItemDTO> itemMap = Optional.ofNullable(response.getItemDTOMap()).orElseGet(Map::of);
        Map<String, SiteDTO> siteMap = Optional.ofNullable(response.getSiteDTOMap()).orElseGet(Map::of);
        Map<String, WarehouseDTO> warehouseMap = Optional.ofNullable(response.getWarehouseDTOMap()).orElseGet(Map::of);

        for (H header : headers) {
            for (T transaction : getTransactions(header)) {
                Long itemId = null;
                Long siteId = null;
                Long warehouseId = null;
                if (ObjectUtils.isNotEmpty(transaction.getItemCode())) {
                    ItemDTO item = itemMap.get(transaction.getItemCode());
                    if (item != null) itemId = item.getId();
                }
                if (ObjectUtils.isNotEmpty(transaction.getSiteCode())) {
                    SiteDTO site = siteMap.get(transaction.getSiteCode());
                    if (site != null) siteId = site.getId();
                }
                if (ObjectUtils.isNotEmpty(transaction.getWarehouseCode())) {
                    WarehouseDTO warehouse = warehouseMap.get(transaction.getWarehouseCode());
                    if (warehouse != null) warehouseId = warehouse.getId();
                }
                applyReferenceIds(transaction, itemId, siteId, warehouseId);
            }
        }
    }

    protected abstract void applyReferenceIds(T transaction, Long itemId, Long siteId, Long warehouseId);

    @Override
    public ImportResult importData(RequestContext context, List<H> headers, boolean autoCode) {
        ImportErrors errors = new ImportErrors();
        int successCount = 0;

        RefTransactionResponse<T> response = initData(context, headers);

        for (H header : headers) {
            validateHeader(header, response, errors);

            if (!autoCode && ObjectUtils.isEmpty(header.getCode())) {
                errors.addHeader(getCheckId(header), "code", ApplicationConstants.ValidationCode.not_blank_code);
            }

            if (errors.getHeaders().containsKey(getCheckId(header))) {
                continue;
            }

            // Build header
            buildHeader(context, header, response);

            for (T transaction : getTransactions(header)) {
                // Build transaction
                buildTransaction(context, header, transaction);
                validateTransaction(header, transaction, response, errors);

                if (errors.getTransactions().containsKey(transaction.getCheckId())) {
                    continue;
                }

                // Xu ly nghiep vu
                processBusinessTransaction(context, header, transaction, response, errors);
            }

            if (DUPLICATE_STORAGE_TYPES.contains(getType())) {
                List<T> validTransactions = getTransactions(header).stream()
                        .filter(tx -> !errors.getTransactions().containsKey(tx.getCheckId()))
                        .toList();
                Map<Long, List<InfoMessageDTO>> dupErrors = new LinkedHashMap<>();
                DuplicateItemStorageValidator.validateForSave(
                        header.getCode(), true, List.of(), validTransactions, Map.of(), dupErrors
                );
                errors.addTransactionErrors(dupErrors);
            }

            successCount++;
        }

        if (errors.hasError()) {
            return ImportResult.errors(successCount, errors);
        }

        // Cau hinh sinh ma tu dong
        // Lay cuoi cung vi Call service MD lay duoc ma, nhung khi bi loi nghiep vu no khong rollback Code
        // VD:
        // Lan thu nhat: Sinh 10 ma, 1,2,3..., 10, goi MD truoc ma nghiep vu co loi thi MD khong co doan code rollback Code
        // Lan thu 2: Sinh 10 ma no lai la: 11,12,13..., 20
        // ---> Vi the phai goi cuoi de map lai du lieu
        Map<Integer, String> genCodeByMap = resolveGenCodeMap(context, headers, autoCode);

        // Map du lieu header voi transaction
        processBindData(headers, genCodeByMap, response);

        // Luu du lieu
        saveBatchAll(context, headers, response);

        return ImportResult.success(successCount);
    }

    private static final Set<ApplicationConstants.BusinessType> DUPLICATE_STORAGE_TYPES = Set.of(
            ApplicationConstants.BusinessType.PR,
            ApplicationConstants.BusinessType.PO,
            ApplicationConstants.BusinessType.GR
    );

    protected abstract Map<Integer, String> generateCodeByMap(RequestContext context, Integer count);

    // Chi sinh code cho cac header dang trong code, va chi khi autoCode = true
    private Map<Integer, String> resolveGenCodeMap(RequestContext context, List<H> headers, boolean autoCode) {
        Map<Integer, String> genCodeByMap = new HashMap<>();
        if (!autoCode) {
            return genCodeByMap;
        }

        List<Integer> needCodeIndexes = new ArrayList<>();
        for (int i = 0; i < headers.size(); i++) {
            if (ObjectUtils.isEmpty(headers.get(i).getCode())) {
                needCodeIndexes.add(i + 1);
            }
        }

        if (needCodeIndexes.isEmpty()) {
            return genCodeByMap;
        }

        Map<Integer, String> generated = generateCodeByMap(context, needCodeIndexes.size());
        for (int i = 0; i < needCodeIndexes.size(); i++) {
            genCodeByMap.put(needCodeIndexes.get(i), generated.get(i + 1));
        }

        return genCodeByMap;
    }

    protected void processBindData(List<H> headers, Map<Integer, String> genCodeByMap, RefTransactionResponse<T> response) {
        for (int i = 0; i < headers.size(); i++) {
            H header = headers.get(i);

            if (ObjectUtils.isEmpty(header.getCode())) {
                String code = genCodeByMap.get(i + 1);
                if (ObjectUtils.isEmpty(code)) {
                    throw new BusinessException(
                            ApplicationConstants.ValidationCode.not_found_config_generate_code,
                            "Index=" + (i + 1)
                    );
                }
                header.setCode(code);
            }

            response.getHeaderIds().add(header.getId());

            for (T transaction : getTransactions(header)) {
                transaction.setHeaderCode(header.getCode());
                response.getTransactionDTOMap().put(transaction.getId(), transaction);
            }
        }
    }

    protected abstract void setCheckId(H header);

    protected abstract Long getCheckId(H header);

    protected abstract Instant getDate(H header);

    protected abstract List<T> getTransactions(H header);

    protected abstract void validateHeader(H header, RefTransactionResponse<T> response, ImportErrors errors);

    protected abstract void validateTransaction(H header, T transaction, RefTransactionResponse<T> response, ImportErrors errors);

    protected abstract void buildExtraHeader(RequestContext context, H header, RefTransactionResponse<T> response);

    private void buildHeader(RequestContext context, H header, RefTransactionResponse<T> response) {
        Instant now = context.getRequestTime();

        // Du lieu chung
        header.setId(snowflakeId.nextId());
        header.setCompanyId(context.getCompanyId());
        header.setCreateBy(context.getRequester());
        header.setUpdateBy(context.getRequester());
        header.setCreateDate(now);
        header.setModifiedDate(now);
        header.setStatus(ApplicationConstants.STATUS_NEW);
        header.setNew(true);

        // Gan them neu can
        buildExtraHeader(context, header, response);
    }

    protected abstract void buildExtraTransaction(RequestContext context, H header, T transaction);

    private void buildTransaction(RequestContext context, H header, T transaction) {
        Instant now = context.getRequestTime();

        // Du lieu chung
        transaction.setCheckId(transaction.getId());
        transaction.setId(snowflakeId.nextId());
        transaction.setHeaderId(header.getId());
        transaction.setHeaderCode(header.getCode());
        transaction.setItemCode(transaction.getItemCode());
        transaction.setWarehouseCode(transaction.getWarehouseCode());
        transaction.setSiteCode(transaction.getSiteCode());
        transaction.setUnit(transaction.getUnit());
        transaction.setQuantity(transaction.getQuantity());
        transaction.setCompanyId(context.getCompanyId());
        transaction.setCreateBy(context.getRequester());
        transaction.setUpdateBy(context.getRequester());
        transaction.setCreateDate(now);
        transaction.setModifiedDate(now);
        transaction.setStatus(ApplicationConstants.STATUS_NEW);
        transaction.setNew(true);

        // Gan them neu can
        buildExtraTransaction(context, header, transaction);
    }

    protected abstract void processBusinessTransaction(
            RequestContext context,
            H header,
            T transaction,
            RefTransactionResponse<T> response,
            ImportErrors errors
    );

    protected abstract void saveBatchAll(RequestContext context, List<H> headers, RefTransactionResponse<T> response);

    protected abstract void collectAllId(IdCollector idCollector, H header);

    protected abstract void collectAllId(IdCollector idCollector, T transaction);

    private IdCollector collectAllIds(List<H> headers) {
        IdCollector idCollector = new IdCollector();

        // Collector dung HashSet/ArrayList va cong viec nay rat nhe. Chay tuan tu
        // tranh race condition, mat ma tham chieu va overhead day task vao CPU pool.
        for (H header : headers) {
            setCheckId(header);
            idCollector.addDate(getDate(header));
            collectAllId(idCollector, header);

            for (T transaction : getTransactions(header)) {
                idCollector.addItemCode(transaction.getItemCode());
                idCollector.addWarehouseCode(transaction.getWarehouseCode());
                idCollector.addSiteCode(transaction.getSiteCode());
                idCollector.addRefCode(transaction.getRefCode());
                collectAllId(idCollector, transaction);
            }
        }

        return idCollector;
    }

    private void setTenantContext(RequestContext context) {
        try {
            TenantManager tenantManager = StaticContextAccessor.getBean(TenantManager.class);
            tenantManager.setCurrentTenant(context.getCompanyId().toString());
        } catch (Exception e) {
            log.error("Failed to set tenant context for async thread: {}", e.getMessage());
        }
    }

    // Lay du lieu dung chung trong DB song song
    protected RefTransactionResponse<T> loadReferences(
            RequestContext context,
            IdCollector idCollector
    ) {
        RefTransactionResponse<T> response = new RefTransactionResponse<>();

        try {
            // Lay danh sach du lieu Unit Info
            CompletableFuture<UnitInfo> unitInfoF =
                    CompletableFuture.supplyAsync(
                            () -> {
                                setTenantContext(context);
                                return unitSharedService.getUnitBaseInfo(context.getCompanyId());
                            },
                            IO_POOL
                    );

            // Lay danh sach du lieu check Dong mo Ky ngan sach
            CompletableFuture<Map<String, CheckPeriodDTO>> checkPeriodF =
                    CompletableFuture.supplyAsync(
                            () -> {
                                setTenantContext(context);
                                return executeErpMdService.getCheckPeriodByMap(
                                        context, ApplicationConstants.MODULE_ID.PO.name(), idCollector.getDates()
                                );
                            },
                            IO_POOL
                    );

            // Lay danh sach du lieu Item
            Set<String> filterItemCodes = new HashSet<>(idCollector.getItemCodes());
            CompletableFuture<Map<String, ItemDTO>> itemF =
                    CompletableFuture.supplyAsync(
                            () -> {
                                setTenantContext(context);
                                return com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                                        sharedItemAPI.getMapByCodes(context, filterItemCodes));
                            },
                            IO_POOL
                    );

            // Lay du lieu Item Warehouse
            CompletableFuture<Map<String, WarehouseDTO>> warehouseF =
                    ObjectUtils.isNotEmpty(idCollector.getWarehouseCodes())
                            ? CompletableFuture.supplyAsync(
                            () -> {
                                setTenantContext(context);
                                return com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                                        sharedWarehouseAPI.getMapByCodes(context, idCollector.getWarehouseCodes()));
                            },
                            IO_POOL
                    )
                            : CompletableFuture.completedFuture(Map.of());

            // Lay du lieu Site
            CompletableFuture<Map<String, SiteDTO>> siteF =
                    ObjectUtils.isNotEmpty(idCollector.getSiteCodes())
                            ? CompletableFuture.supplyAsync(
                            () -> {
                                setTenantContext(context);
                                return com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                                        sharedSiteAPI.getMapByCodes(context, idCollector.getSiteCodes()));
                            },
                            IO_POOL
                    )
                            : CompletableFuture.completedFuture(Map.of());

            // Cho tat ca
            CompletableFuture.allOf(unitInfoF, checkPeriodF, itemF, warehouseF, siteF).join();

            // Result
            response.setUnitInfo(unitInfoF.join());
            response.setCheckPeriodDTOMap(checkPeriodF.join());
            response.setItemDTOMap(itemF.join());
            response.setWarehouseDTOMap(warehouseF.join());
            response.setSiteDTOMap(siteF.join());

            return response;
        } catch (CompletionException e) {
            throw new BusinessException("---> Failed to load reference data: ", e.getCause());
        }
    }

    protected abstract void enrichReferences(
            RequestContext context,
            List<H> headers,
            IdCollector idCollector,
            RefTransactionResponse<T> response
    );

}
