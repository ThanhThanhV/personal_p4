package com.xdp.po.handler.export;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.client.SiteClient;
import com.xdp.scm_inv.sdk.client.WarehouseClient;
import com.xdp.scm_inv.sdk.dto.*;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;

@Slf4j
public abstract class AbstractExportHandler<H extends XDPBaseDTO, T extends BaseTransactionDTO> implements ExportHandler {

    @Autowired
    protected ItemClient itemClient;

    @Autowired
    protected WarehouseClient warehouseClient;

    @Autowired
    protected SiteClient siteClient;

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

    @Override
    public List<ExportResult> process(RequestContext context, ExportRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getIds())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        List<H> headers = getHeaders(context, request.getIds());
        ExportResponse<H> response = initData(context, headers);

        headers.forEach(header -> {
            Map<String, Object> result = buildData(context, header, response);
        });

        return null;
    }

    private ExportResponse<H> initData(RequestContext context, List<H> headers) {
        if (ObjectUtils.isEmpty(headers)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        // Gom thong tin Id de tim kiem
        IdCollector idCollector = collectAllIds(headers);

        // Query song song du lieu
        ExportResponse<H> response = loadReferences(context, idCollector);

        // Query khac (Bo sung lay du lieu mo rong...
        enrichReferences(context, idCollector, response);

        // Gan du lieu Headers
        response.setHeaders(headers);

        return response;
    }

    private IdCollector collectAllIds(List<H> headers) {
        IdCollector idCollector = new IdCollector();

        List<CompletableFuture<Void>> tasks = headers.stream()
                .map(header -> CompletableFuture.runAsync(() -> {
                    if (ObjectUtils.isNotEmpty(getSiteId(header))) {
                        idCollector.addSiteId(getSiteId(header));
                    }

                    for (T transaction : getTransactions(header)) {
                        if (ObjectUtils.isNotEmpty(transaction.getItemId())) {
                            idCollector.addItemId(transaction.getItemId());
                        }
                        if (ObjectUtils.isNotEmpty(transaction.getWarehouseId())) {
                            idCollector.addWarehouseId(transaction.getWarehouseId());
                        }
                        if (ObjectUtils.isNotEmpty(transaction.getSiteId())) {
                            idCollector.addSiteId(transaction.getSiteId());
                        }
                        if (ObjectUtils.isNotEmpty(transaction.getRefCode())) {
                            idCollector.addRefCode(transaction.getRefCode());
                        }
                    }
                }, CPU_POOL))
                .toList();

        CompletableFuture.allOf(
                tasks.toArray(new CompletableFuture[0])
        ).join();

        return idCollector;
    }

    // Lay du lieu dung chung trong DB song song
    protected ExportResponse<H> loadReferences(
            RequestContext context,
            IdCollector idCollector
    ) {
        ExportResponse<H> response = new ExportResponse<>();

        try {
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

            // Lay du lieu Warehouse
            CompletableFuture<Map<Long, WarehouseDTO>> warehouseF =
                    CompletableFuture.supplyAsync(
                            () -> warehouseClient.getMapByIds(context, idCollector.getWarehouseIds()),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Warehouse: ", e);
                        return Map.of();
                    });

            // Lay du lieu Site
            CompletableFuture<Map<Long, SiteDTO>> siteF =
                    CompletableFuture.supplyAsync(
                            () -> siteClient.getMapByIds(context, idCollector.getSiteIds()),
                            IO_POOL
                    ).exceptionally(e -> {
                        log.error("---> Error fetching Site: ", e);
                        return Map.of();
                    });

            // Cho tat ca
            CompletableFuture.allOf(itemF, warehouseF, siteF).join();

            // Result
            response.setItemDTOMap(itemF.join());
            response.setWarehouseDTOMap(warehouseF.join());
            response.setSiteDTOMap(siteF.join());

            return response;
        } catch (CompletionException e) {
            throw new BusinessException("---> Failed to load reference data: ", e.getCause());
        }
    }

    protected abstract Long getSiteId(H header);

    protected abstract List<H> getHeaders(RequestContext context, Set<Long> ids);

    protected abstract List<T> getTransactions(H header);

    protected abstract Map<String, Object> buildData(RequestContext context, H header, ExportResponse<H> response);

    protected abstract void enrichReferences(
            RequestContext context,
            IdCollector idCollector,
            ExportResponse<H> response
    );

}
