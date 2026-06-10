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
import com.xdp.po.utils.IdCollector;
import com.xdp.scm_inv.sdk.api.SharedSiteAPI;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.erp.CheckPeriodDTO;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import jakarta.annotation.PreDestroy;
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
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
public abstract class AbstractImportHandler<
        H extends XDPBaseDTO,
        T extends BaseTransactionDTO
        > implements ImportHandler<H> {

    final SnowflakeId snowflakeId = SnowflakeId.getInstance();

    @Autowired
    protected SupportService supportService;

    @Autowired
    protected ItemClient itemClient;

    @Autowired
    protected UnitSharedService unitSharedService;

    @Autowired
    protected SharedWarehouseAPI sharedWarehouseAPI;

    @Autowired
    protected SharedSiteAPI sharedSiteAPI;

    @Autowired
    protected ExecuteErpMdService executeErpMdService;

    @Autowired
    @Qualifier("ioPool")
    protected ExecutorService IO_POOL;

    @Autowired
    @Qualifier("cpuPool")
    protected ExecutorService CPU_POOL;

    @PreDestroy
    public void shutdownPools() {
        log.info("---> Shutting down common thread pools ---> AbstractImportHandler()");
        IO_POOL.shutdown();
        CPU_POOL.shutdown();
    }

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

        // 3. Bo sung lay du lieu mo rong (ItemWarehouse, LotTransaction,...)
        enrichReferences(context, headers, idCollector, response);

        return response;
    }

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
        transaction.setItemId(transaction.getItemId());
        transaction.setWarehouseId(transaction.getWarehouseId());
        transaction.setSiteId(transaction.getSiteId());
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

        List<CompletableFuture<Void>> tasks = headers.stream()
                .map(header -> CompletableFuture.runAsync(() -> {
                    setCheckId(header);
                    idCollector.addDate(getDate(header));

                    collectAllId(idCollector, header);

                    for (T transaction : getTransactions(header)) {
                        idCollector.addItemId(transaction.getItemId());
                        idCollector.addWarehouseId(transaction.getWarehouseId());
                        idCollector.addSiteId(transaction.getSiteId());
                        idCollector.addRefCode(transaction.getRefCode());

                        collectAllId(idCollector, transaction);
                    }
                }, CPU_POOL))
                .toList();

        CompletableFuture.allOf(
                tasks.toArray(new CompletableFuture[0])
        ).join();

        return idCollector;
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
                            () -> unitSharedService.getUnitBaseInfo(context.getCompanyId()),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Unit Info", e);
                        return new UnitInfo();
                    });

            // Lay danh sach du lieu check Dong mo Ky ngan sach
            CompletableFuture<Map<String, CheckPeriodDTO>> checkPeriodF =
                    CompletableFuture.supplyAsync(
                            () -> executeErpMdService.getCheckPeriodByMap(
                                    context, ApplicationConstants.MODULE_ID.PO.name(), idCollector.getDates()
                            ),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Check Period: ", e);
                        return Map.of();
                    });

            // Lay danh sach du lieu Item
            Set<Long> filterItemIds = new HashSet<>(idCollector.getItemIds());
            CompletableFuture<Map<Long, ItemDTO>> itemF =
                    CompletableFuture.supplyAsync(
                            () -> itemClient.getMapByIds(context, filterItemIds),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Item: ", e);
                        return Map.of();
                    });

            // Lay du lieu Item Warehouse
            CompletableFuture<Map<Long, WarehouseDTO>> warehouseF =
                    ObjectUtils.isNotEmpty(idCollector.getSiteIds())
                            ? CompletableFuture.supplyAsync(
                            () -> sharedWarehouseAPI.getBySiteIds(context, idCollector.getSiteIds())
                                    .stream()
                                    .collect(Collectors.toMap(WarehouseDTO::getId, Function.identity())),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Warehouse: ", e);
                        return Map.of();
                    })
                            : CompletableFuture.completedFuture(Map.of());

            // Lay du lieu Site
            CompletableFuture<Map<Long, SiteDTO>> siteF =
                    ObjectUtils.isNotEmpty(idCollector.getSiteIds())
                            ? CompletableFuture.supplyAsync(
                            () -> sharedSiteAPI.getByIds(context, idCollector.getSiteIds())
                                    .stream()
                                    .collect(Collectors.toMap(SiteDTO::getId, Function.identity())),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Site: ", e);
                        return Map.of();
                    })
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