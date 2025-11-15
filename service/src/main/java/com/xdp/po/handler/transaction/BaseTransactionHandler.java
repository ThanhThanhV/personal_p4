package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.TransactionTotalDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import com.xdp.scm_po.sdk.dto.response.RefTransactionResponse;
import jakarta.annotation.PreDestroy;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
import java.util.stream.Collectors;

@Slf4j
public abstract class BaseTransactionHandler<H extends BaseTransactionDTO> {

    @Autowired
    protected SharedItemAPI sharedItemAPI;

    protected final DataSource dataSource;

    @Autowired
    protected BaseTransactionHandler(TenantManager tenantManager) {
        this.dataSource = tenantManager.getCurrentDataSource();
    }

    protected Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    // Thread pool chung IO-bound
    protected static final ExecutorService IO_POOL = new ThreadPoolExecutor(
            Math.max(4, Runtime.getRuntime().availableProcessors() / 2),
            Math.max(8, Runtime.getRuntime().availableProcessors()),
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(20000),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    // Thread pool chung CPU-bound
    protected static final ExecutorService CPU_POOL = Executors.newWorkStealingPool(
            Math.max(4, Runtime.getRuntime().availableProcessors())
    );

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
            Long headerId,
            TransactionRequest<H> request
    ) {
        List<H> records = request.getTransactions();
        boolean showError = request.isShowError();
        Set<Long> deleteIds = request.getDeleteIds();

        Map<Long, List<InfoMessageDTO>> infoMessages = new ConcurrentHashMap<>();
        if (ObjectUtils.isEmpty(records) && ObjectUtils.isEmpty(deleteIds)) return infoMessages;

        // 1, Gom danh sach ID (itemId, warehouseId, siteId...)
        IdCollector idCollector = collectAllIds(records);

        // 2, Load du lieu tham chieu tu nhieu nguon (Song song)
        RefTransactionResponse<H> refResponse = loadReferences(context, idCollector, deleteIds);

        // 3.1, Bo sung lay du lieu mo rong (ItemWarehouse, LotTransaction,...)
        enrichReferences(context, headerId, idCollector, refResponse, records);

        // 3.2, Bo sung lay du lieu mo rong (ItemWarehouse, LotTransaction,...)
        enrichReferences(context, showError, headerId, idCollector, refResponse, records, infoMessages);

        // 4, Goi handler nghiep vu tuong ung
        BusinessHandler<H> handler = getBusinessHandler();

        // 5, Neu có xoa thi xu ly Xoa
        if (ObjectUtils.isNotEmpty(deleteIds)) {
            handler.processDelete(context, deleteIds, refResponse, infoMessages);
        }

        // 6, Xu ly nghiep vu (validate, tinh toan, cap nhap refResponse)
        handler.processBusiness(context, headerId, request, refResponse, infoMessages);

        if (ObjectUtils.isNotEmpty(infoMessages)) {
            return infoMessages;
        }

        // 7, Luu batch toan bo du lieu
        persistAll(context, headerId, refResponse, deleteIds);

        return infoMessages;
    }

    // Gom du lieu IDs
    protected IdCollector collectAllIds(List<H> records) {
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
    protected RefTransactionResponse<H> loadReferences(RequestContext context, IdCollector idCollector, Set<Long> deleteIds) {
        try {
            CompletableFuture<Map<Long, ItemDTO>> itemF =
                    CompletableFuture.supplyAsync(() -> {
                        List<ItemDTO> itemDTOs = sharedItemAPI.getByIds(context.getCompanyId(), context.getRequester(), List.copyOf(idCollector.getItemIds()));
                        return ObjectUtils.isNotEmpty(itemDTOs)
                                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                                : new HashMap<>();
                    }, IO_POOL);

            CompletableFuture.allOf(itemF)
                    .orTimeout(30, TimeUnit.SECONDS)
                    .exceptionally(e -> {
                        log.error("---> Timeout loading reference data: {}", e.getMessage());
                        return null;
                    })
                    .join();

            RefTransactionResponse<H> response = new RefTransactionResponse<>();
            response.setItemDTOMap(itemF.join());
            response.setDeleteIds(deleteIds);

            return response;
        } catch (CompletionException e) {
            throw new BusinessException("---> Failed to load reference data: " + e.getCause().getMessage());
        }
    }

    // Cho phep handler con override them ref (VD: GI can load itemWarehouse, itemSite...)
    protected void enrichReferences(
            RequestContext context,
            Long headerId,
            IdCollector idCollector,
            RefTransactionResponse<H> refResponse,
            List<H> records
    ) {
        // Mac dinh trong, child override khi can
    }

    // Cho phep handler con override them ref (VD: GI can load itemWarehouse, itemSite...)
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            Long headerId,
            IdCollector idCollector,
            RefTransactionResponse<H> refResponse,
            List<H> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        // Mac dinh trong, child override khi can
    }

    // Child provides BusinessHandler implementation
    protected abstract BusinessHandler<H> getBusinessHandler();

    // Luu du lieu theo batch
    protected void persistAll(RequestContext context, Long headerId, RefTransactionResponse<H> refResponse, Set<Long> deleteIds) {
        System.out.println("---> BaseTransactionHandler.persistAll()");
    }

    /**
     * Tinh tong chung cho 1 danh sach transaction.
     * Child handler có thể override để tính thêm các field khác.
     */
    protected TransactionTotalDTO calculateTotals(List<H> records) {
        TransactionTotalDTO totalDTO = new TransactionTotalDTO();

        for (H record : records) {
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
    protected void processAdditionalTotals(H record, TransactionTotalDTO totalDTO) {
        // Mac dinh 0 lam gi
    }

}