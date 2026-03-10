package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.scm_inv.sdk.api.SharedSiteAPI;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.*;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import jakarta.annotation.PreDestroy;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import javax.sql.DataSource;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
public abstract class BaseTransactionHandler<H, Z extends BaseTransactionDTO> {

    @Autowired
    protected ItemClient itemClient;

    @Autowired
    protected SharedWarehouseAPI sharedWarehouseAPI;

    @Autowired
    protected SharedSiteAPI sharedSiteAPI;

    @Autowired
    @Qualifier("ioPool")
    protected ExecutorService IO_POOL;

    @Autowired
    @Qualifier("cpuPool")
    protected ExecutorService CPU_POOL;

    @Autowired
    protected TenantManager tenantManager;

    public DataSource getDataSource(RequestContext context) {
        try {
            TenantManager tenantManager = StaticContextAccessor.getBean(TenantManager.class);
            tenantManager.setCurrentTenant(context.getCompanyId().toString());
            return tenantManager.getCurrentDataSource();
        } catch (Exception e) {
            log.error("---> BaseTransactionHandler.getDataSource() ---> Error: {}", e.getMessage(), e);
        }
        return null;
    }

    @PreDestroy
    public void shutdownPools() {
        log.info("---> Shutting down common thread pools");
        IO_POOL.shutdown();
        CPU_POOL.shutdown();
    }

    public abstract List<String> getTypes();

    // Entry point xu ly giao dich chung
    @Transactional
    public Map<Long, List<InfoMessageDTO>> processSave(
            RequestContext context,
            H header,
            TransactionRequest<Z> request
    ) {
        List<Z> records = request.getTransactions();
        boolean showError = request.isShowError();
        Set<Long> deleteIds = request.getDeleteIds();

        Map<Long, List<InfoMessageDTO>> infoMessages = new ConcurrentHashMap<>();
        if (ObjectUtils.isEmpty(records) && ObjectUtils.isEmpty(deleteIds)) return infoMessages;

        // 1, Gom danh sach ID (itemId, warehouseId, siteId...)
        IdCollector idCollector = collectAllIds(records);

        // 2, Load du lieu tham chieu tu nhieu nguon (Song song)
        RefTransactionResponse<Z> refResponse = loadReferences(context, idCollector, deleteIds);

        // 3.1, Bo sung lay du lieu mo rong (ItemWarehouse, LotTransaction,...)
        enrichReferences(context, header, idCollector, refResponse, records);

        // 3.2, Bo sung lay du lieu mo rong (ItemWarehouse, LotTransaction,...)
        enrichReferences(context, showError, header, idCollector, refResponse, records, infoMessages);
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            return infoMessages;
        }

        // 4, Goi handler nghiep vu tuong ung
        BusinessHandler<H, Z> handler = getBusinessHandler();

        // 5, Neu có xoa thi xu ly Xoa
        if (ObjectUtils.isNotEmpty(deleteIds)) {
            handler.processDelete(context, deleteIds, refResponse, infoMessages);
        }

        // 6, Xu ly nghiep vu (validate, tinh toan, cap nhap refResponse)
        handler.processBusiness(context, header, request, refResponse, infoMessages);

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            return infoMessages;
        }

        // 7, Luu batch toan bo du lieu
        persistAll(context, header, refResponse, deleteIds);

        return infoMessages;
    }

    // Gom du lieu IDs
    protected IdCollector collectAllIds(List<Z> records) {
        if (ObjectUtils.isEmpty(records)) {
            return new IdCollector();
        }

        IdCollector idCollector = new IdCollector();
        records.parallelStream().forEach(record -> {
            idCollector.addRecordId(record.getId());
            idCollector.addItemId(record.getItemId());
            idCollector.addWarehouseId(record.getWarehouseId());
            idCollector.addSiteId(record.getSiteId());
            idCollector.addRefCode(record.getRefCode());
        });
        return idCollector;
    }

    // Lay du lieu dung chung trong DB song song
    protected RefTransactionResponse<Z> loadReferences(RequestContext context, IdCollector idCollector, Set<Long> deleteIds) {
        try {
            CompletableFuture<Map<Long, ItemDTO>> itemF =
                    CompletableFuture.supplyAsync(() -> itemClient.getMapByID(context, idCollector.getItemIds()), IO_POOL);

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

            CompletableFuture.allOf(itemF, siteF, warehouseF)
                    .orTimeout(30, TimeUnit.SECONDS)
                    .exceptionally(e -> {
                        log.error("---> Timeout loading reference data: {}", e.getMessage());
                        return null;
                    })
                    .join();

            RefTransactionResponse<Z> response = new RefTransactionResponse<>();
            response.setItemDTOMap(itemF.join());
            response.setWarehouseDTOMap(warehouseF.join());
            response.setSiteDTOMap(siteF.join());
            response.setDeleteIds(deleteIds);

            return response;
        } catch (CompletionException e) {
            throw new BusinessException("---> Failed to load reference data: " + e.getCause().getMessage());
        }
    }

    // Cho phep handler con override them ref (VD: GI can load itemWarehouse, itemSite...)
    protected void enrichReferences(
            RequestContext context,
            H header,
            IdCollector idCollector,
            RefTransactionResponse<Z> refResponse,
            List<Z> records
    ) {
        // Mac dinh trong, child override khi can
    }

    // Cho phep handler con override them ref (VD: GI can load itemWarehouse, itemSite...)
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            H header,
            IdCollector idCollector,
            RefTransactionResponse<Z> refResponse,
            List<Z> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        // Mac dinh trong, child override khi can
    }

    // Child provides BusinessHandler implementation
    protected abstract BusinessHandler<H, Z> getBusinessHandler();

    // Luu du lieu theo batch
    protected void persistAll(RequestContext context, H header, RefTransactionResponse<Z> refResponse, Set<Long> deleteIds) {
        System.out.println("---> BaseTransactionHandler.persistAll()");
    }

    /**
     * Tinh tong chung cho 1 danh sach transaction.
     * Child handler có thể override để tính thêm các field khác.
     */
    protected TransactionTotalDTO calculateTotals(List<Z> records) {
        TransactionTotalDTO totalDTO = new TransactionTotalDTO();

        for (Z record : records) {
            if (ObjectUtils.isNotEmpty(record.getTotalAmount())) {
                totalDTO.setTotalAmount(totalDTO.getTotalAmount().add(record.getTotalAmount()));
            }
            // Hook cho child override de them logic tinh toan dac thu
            processAdditionalTotals(record, totalDTO);
        }

        return totalDTO;
    }

    /**
     * Child override neu muon tinh toan them bien khac
     */
    protected void processAdditionalTotals(Z record, TransactionTotalDTO totalDTO) {
        // Mac dinh 0 lam gi
    }

}