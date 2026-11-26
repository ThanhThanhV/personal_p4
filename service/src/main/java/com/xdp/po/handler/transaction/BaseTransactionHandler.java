package com.xdp.po.handler.transaction;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantManager;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.SiteDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.utils.DuplicateItemStorageValidator;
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
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
public abstract class BaseTransactionHandler<H, Z extends BaseTransactionDTO> {

    @Autowired
    protected MdPoCatalog mdCatalog;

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
        if (ObjectUtils.isEmpty(records) && ObjectUtils.isEmpty(deleteIds)) {
            if (ObjectUtils.isNotEmpty(header)) {
                updateHeader(context, header);
            }
            return infoMessages;
        }

        // 1, Gom danh sach Code (itemCode, warehouseCode, siteCode...)
        IdCollector idCollector = collectAllIds(records);

        // 2, Load du lieu tham chieu tu nhieu nguon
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

        // 6.5, Kiem tra rang buoc toan phieu truoc khi ghi DB (vd: chan trung hang cung nha may/kho/vi tri)
        validateBeforePersist(context, header, request, refResponse, infoMessages);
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
        records.forEach(record -> {
            idCollector.addRecordId(record.getId());
            idCollector.addItemCode(record.getItemCode());
            idCollector.addWarehouseCode(record.getWarehouseCode());
            idCollector.addSiteCode(record.getSiteCode());
            idCollector.addRefCode(record.getRefCode());
        });
        return idCollector;
    }

    // Lay du lieu dung chung trong DB
    protected RefTransactionResponse<Z> loadReferences(RequestContext context,
                                                       IdCollector idCollector,
                                                       Set<Long> deleteIds) {
        try {
            // 1. Item
            Map<String, ItemDTO> itemMap = Map.of();
            if (ObjectUtils.isNotEmpty(idCollector.getItemCodes())) {
                itemMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        mdCatalog.itemsWithExchangesByCodes(context, idCollector.getItemCodes()));
            }

            // 3. Site
            Map<String, SiteDTO> siteMap = Map.of();
            List<SiteDTO> siteList = List.of();
            if (ObjectUtils.isNotEmpty(idCollector.getSiteCodes())) {
                try {
                    siteMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                            mdCatalog.sitesByCodes(context, idCollector.getSiteCodes()));
                    siteList = List.copyOf(siteMap.values());
                } catch (Exception e) {
                    log.error("---> Error fetching Site: ", e);
                    siteMap = Map.of();
                }
            }

            // 2. Warehouse
            Map<String, WarehouseDTO> warehouseMap = Map.of();
            if (ObjectUtils.isNotEmpty(idCollector.getSiteCodes())) {
                try {
                    Set<Long> siteIds = siteList.stream()
                            .map(SiteDTO::getId)
                            .filter(java.util.Objects::nonNull)
                            .collect(Collectors.toSet());
                    if (ObjectUtils.isNotEmpty(siteIds)) {
                        warehouseMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                                        mdCatalog.warehousesBySiteIds(context, siteIds))
                                .stream()
                                .collect(Collectors.toMap(WarehouseDTO::getCode, Function.identity(), (a, b) -> a));
                    }
                } catch (Exception e) {
                    log.error("---> Error fetching Warehouse: ", e);
                    warehouseMap = Map.of();
                }
            }
            if (warehouseMap.isEmpty() && ObjectUtils.isNotEmpty(idCollector.getWarehouseCodes())) {
                try {
                    warehouseMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                            mdCatalog.warehousesByCodes(context, idCollector.getWarehouseCodes()));
                } catch (Exception e) {
                    log.error("---> Error fetching Warehouse by codes: ", e);
                }
            }

            // 4. Build response
            RefTransactionResponse<Z> response = new RefTransactionResponse<>();
            response.setItemDTOMap(itemMap);
            response.setWarehouseDTOMap(warehouseMap);
            response.setSiteDTOMap(siteMap);
            response.setDeleteIds(deleteIds);

            return response;
        } catch (Exception e) {
            throw new BusinessException("---> Failed to load reference data: " + e.getMessage());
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

    // Hook validate toan phieu sau processBusiness va truoc khi persistAll
    protected void validateBeforePersist(
            RequestContext context,
            H header,
            TransactionRequest<Z> request,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        // Mac dinh trong, handler con override khi can
    }

    protected void validateDuplicateItemStorage(
            String headerCode,
            TransactionRequest<Z> request,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        validateDuplicateItemStorage(headerCode, refResponse.getTransactionDTOMap().values(), request, refResponse, infoMessages);
    }

    protected void validateDuplicateItemStorage(
            String headerCode,
            Collection<Z> existingLines,
            TransactionRequest<Z> request,
            RefTransactionResponse<Z> refResponse,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        DuplicateItemStorageValidator.validateForSave(
                headerCode, request.isShowError(), existingLines,
                request.getTransactions(), refResponse.getTransactionDTOMap(), infoMessages
        );
    }

    // Luu du lieu theo batch
    protected void persistAll(RequestContext context, H header, RefTransactionResponse<Z> refResponse, Set<Long> deleteIds) {
        System.out.println("---> BaseTransactionHandler.persistAll()");
    }

    // Cap nhap Header
    protected void updateHeader(RequestContext context, H header) {
        System.out.println("---> BaseTransactionHandler.updateHeader()");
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
