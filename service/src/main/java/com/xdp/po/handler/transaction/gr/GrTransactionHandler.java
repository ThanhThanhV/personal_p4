package com.xdp.po.handler.transaction.gr;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.tenant.TenantNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.repository.custom.StockLimitHistoryCustomRepo;
import com.xdp.po.repository.custom.GrTransactionCustomRepo;
import com.xdp.po.service.GrHeaderService;
import com.xdp.po.service.GrReceiptExpiryService;
import com.xdp.po.service.GrStockLimitService;
import com.xdp.po.service.GrInvSyncConfigService;
import com.xdp.po.service.RefUsageService;
import com.xdp.po.service.base.BaseRefUsageService;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.TransactionTotalDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Điều phối thêm/sửa/xóa các dòng GR cùng đầu phiếu theo cơ chế batch hiện hữu.
 *
 * <p>Nạp bản DB và Item trước vòng xử lý. Từng dòng capture HSD bằng bản đối chiếu
 * tin cậy; trước persist kiểm tra lại toàn bộ dòng còn lại, kể cả khi chỉ đổi ngày
 * đầu phiếu hoặc xóa dòng. syncAuto lấy từ cấu hình server.</p>
 *
 * <p>Caller giữ transaction. Ghi JDBC qua DataSource Spring, không commit tại handler;
 * xung đột version phải rollback cả phiếu, không lưu một phần ngày/snapshot hoặc lượng/giá.</p>
 */
@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PROTECTED)
public class GrTransactionHandler extends BaseTransactionHandler<GrHeaderDTO, GrTransactionDTO> {

    final RefUsageService<PoTransactionDTO, GrTransactionDTO> refUsageService;
    final GrHeaderService grHeaderService;

    final PoHeaderRepo poHeaderRepo;
    final PoTransactionRepo poTransactionRepo;
    final GrHeaderCustomRepo grHeaderCustomRepo;
    final GrTransactionRepo grTransactionRepo;
    final GrTransactionCustomRepo grTransactionCustomRepo;
    final EntityReferenceResolver entityReferenceResolver;
    final GrHeaderRepo grHeaderRepo;

    final GrReceiptExpiryService grReceiptExpiryService;

    final GrInvSyncConfigService grInvSyncConfigService;

    final GrStockLimitService grStockLimitService;

    final DataSource springDataSource;

    protected GrTransactionBusiness getBusiness() {
        return StaticContextAccessor.getBean(GrTransactionBusiness.class);
    }

    protected GrTransactionHandler(
            RefUsageService<PoTransactionDTO, GrTransactionDTO> refUsageService,
            GrHeaderService grHeaderService,
            PoHeaderRepo poHeaderRepo,
            PoTransactionRepo poTransactionRepo,
            GrHeaderCustomRepo grHeaderCustomRepo,
            GrTransactionRepo grTransactionRepo,
            GrTransactionCustomRepo grTransactionCustomRepo,
            EntityReferenceResolver entityReferenceResolver,
            GrHeaderRepo grHeaderRepo,
            GrReceiptExpiryService grReceiptExpiryService,
            GrInvSyncConfigService grInvSyncConfigService,
            GrStockLimitService grStockLimitService,
            DataSource springDataSource
    ) {
        this.refUsageService = refUsageService;
        this.grHeaderService = grHeaderService;
        this.poHeaderRepo = poHeaderRepo;
        this.poTransactionRepo = poTransactionRepo;
        this.grHeaderCustomRepo = grHeaderCustomRepo;
        this.grTransactionRepo = grTransactionRepo;
        this.grTransactionCustomRepo = grTransactionCustomRepo;
        this.entityReferenceResolver = entityReferenceResolver;
        this.grHeaderRepo = grHeaderRepo;
        this.grReceiptExpiryService = grReceiptExpiryService;
        this.grInvSyncConfigService = grInvSyncConfigService;
        this.grStockLimitService = grStockLimitService;
        this.springDataSource = springDataSource;
    }

    @Override
    public DataSource getDataSource(RequestContext context) {
        try {
            tenantManager.setCurrentTenant(context.getCompanyId().toString());
            // Dùng đúng DataSource Spring đã bind transaction, tránh lấy connection ngoài transaction.
            return springDataSource;
        } catch (TenantNotFoundException error) {
            throw new IllegalStateException("Không xác định được datasource của công ty", error);
        }
    }

    @Override
    protected BusinessHandler<GrHeaderDTO, GrTransactionDTO> getBusinessHandler() {
        return getBusiness();
    }

    @Override
    public List<String> getTypes() {
        return List.of(
                BusinessType.GR.getValue(),
                BusinessType.GR_PO.getValue()
        );
    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            GrHeaderDTO headerDTO,
            IdCollector idCollector,
            RefTransactionResponse<GrTransactionDTO> refResponse,
            List<GrTransactionDTO> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        headerDTO.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());
        // Có thể chỉ xóa dòng và đổi ngày đầu phiếu; vẫn nạp các dòng còn lại để tính lại HSD.
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.getGrTransactionDTOsBy(
                context.getCompanyId(), headerDTO.getId(), refResponse.getDeleteIds())) {
            refResponse.setTransactionDTOMap(stream.collect(Collectors.toMap(GrTransactionDTO::getId, line -> line)));
        }
        if (ObjectUtils.isEmpty(records)) {
            return;
        }

        long start = System.currentTimeMillis();
        log.info("[GrTransactionHandler.enrichReferences] START for headerId: {}, records count: {}", headerDTO.getId(), records.size());

        try {
            long t1 = System.currentTimeMillis();
            List<GrTransactionDTO> stockScope = Stream.concat(records.stream(),
                    refResponse.getTransactionDTOMap().values().stream()).toList();
            // Nạp cả dòng giữ nguyên theo batch; dùng lại map Item/Site/Warehouse, không lookup từng dòng.
            entityReferenceResolver.resolveGrTransactionsForSave(context, stockScope, refResponse);
            GrStockLimitService.Check stockCheck = grStockLimitService.prepare(context, headerDTO, stockScope);
            grStockLimitService.completeExchanges(context, stockCheck, refResponse.getItemDTOMap().values());
            refResponse.setStockLimitCheck(stockCheck);


            log.info("[GrTransactionHandler.enrichReferences] resolveGrTransactionsForSave completed in {}ms", System.currentTimeMillis() - t1);

            Set<String> refHeaderCodes = ConcurrentHashMap.newKeySet();
            Set<Long> refIds = ConcurrentHashMap.newKeySet();

            records.parallelStream().forEach(record -> {
                if (ObjectUtils.isNotEmpty(record.getRefHeaderCode())) {
                    refHeaderCodes.add(record.getRefHeaderCode());
                }
                if (ObjectUtils.isNotEmpty(record.getRefId())) {
                    refIds.add(record.getRefId());
                }
            });

            long t3 = System.currentTimeMillis();
            Map<String, PoHeaderDTO> poHeaderDTOByMap;
            try (Stream<PoHeaderDTO> stream = poHeaderRepo.getByCodes(context.getCompanyId(), refHeaderCodes)) {
                poHeaderDTOByMap = stream.collect(Collectors.toMap(PoHeaderDTO::getCode, header -> header));
            }
            refResponse.setPoHeaderDTOMap(poHeaderDTOByMap);
            log.info("[GrTransactionHandler.enrichReferences] poHeaderRepo.getByCodes completed in {}ms", System.currentTimeMillis() - t3);

            long t4 = System.currentTimeMillis();
            List<PoTransactionDTO> poTransactionDTOs = new ArrayList<>();
            Map<Long, PoTransactionDTO> poTransactionDTOMap = new HashMap<>();
            try (Stream<PoTransactionDTO> stream = poTransactionRepo.getByIds(context.getCompanyId(), refIds)) {
                stream.forEach(transactionDTO -> {
                    poTransactionDTOs.add(transactionDTO);
                    poTransactionDTOMap.put(transactionDTO.getId(), transactionDTO);
                });
            }
            refResponse.setPoTransactionDTOMap(poTransactionDTOMap);
            log.info("[GrTransactionHandler.enrichReferences] poTransactionRepo.getByIds completed in {}ms", System.currentTimeMillis() - t4);

            if (ObjectUtils.isEmpty(infoMessages) && ObjectUtils.isNotEmpty(refIds)) {
                long t5 = System.currentTimeMillis();
                Map<Long, List<InfoMessageDTO>> checkInfoMessages = grHeaderService.handleRefUsageWithData(
                        context, showError, headerDTO.getCode(), poTransactionDTOs, records,
                        BaseRefUsageService.ActionType.CHECK
                );
                if (ObjectUtils.isNotEmpty(checkInfoMessages)) {
                    infoMessages.putAll(checkInfoMessages);
                }
                log.info("[GrTransactionHandler.enrichReferences] handleRefUsageWithData completed in {}ms", System.currentTimeMillis() - t5);
            }

            log.info("[GrTransactionHandler.enrichReferences] FINISHED in {}ms", System.currentTimeMillis() - start);
        } catch (Exception e) {
            log.error("[GrTransactionHandler.enrichReferences] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    @Override
    protected void validateBeforePersist(
            RequestContext context, GrHeaderDTO headerDTO, TransactionRequest<GrTransactionDTO> request,
            RefTransactionResponse<GrTransactionDTO> refResponse, Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (headerDTO == null || ObjectUtils.isEmpty(headerDTO.getRefCode())) {
            validateDuplicateItemStorage(request, refResponse, infoMessages);
        }
    }

    @Override
    protected void persistAll(RequestContext context, GrHeaderDTO grHeaderDTO, RefTransactionResponse<GrTransactionDTO> response, Set<Long> deleteIds) {
        // List<GrTransactionDTO> processTransactionDTOs = new ArrayList<>(response.getProcessTransactionDTOMap().values());
        List<GrTransactionDTO> transactionDTOs = new ArrayList<>(response.getTransactionDTOMap().values());
        // Bao gồm dòng không sửa khi ngày phiếu đổi; chỉ đọc Item theo batch trước bước ghi.
        grReceiptExpiryService.validateLines(context, grHeaderDTO, transactionDTOs, false,
                response.getItemDTOMap(), response.getStockLimitCheck());

        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                grTransactionCustomRepo.deleteByIds(connection, context, deleteIds);
            }

            if (ObjectUtils.isNotEmpty(transactionDTOs)) {
                grTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);
            }

            // Tinh tong
            // TransactionTotalDTO totalDTO = calculateTotals(transactionDTOs);
            // grHeaderDTO.setTotalAmount(totalDTO.getTotalAmount());

            // Luu PrHeader
            grHeaderCustomRepo.processSaveAll(connection, context, List.of(grHeaderDTO));

            // Xu ly subclass thuc hien them custom save logic
            postPersist(context, connection, response);

            grHeaderRepo.updateTotalAmount(context.getCompanyId(), Set.of(grHeaderDTO.getId()));
            grReceiptExpiryService.record(context, grHeaderDTO, StockLimitHistoryCustomRepo.SAVE);
        } catch (Exception e) {
            log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new BusinessException("1997", e.getMessage(), e);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    protected void updateHeader(RequestContext context, GrHeaderDTO headerDTO) {
        headerDTO.setSyncAuto(grInvSyncConfigService.effective(context, null).syncAuto());
        List<GrTransactionDTO> lines;
        try (Stream<GrTransactionDTO> stream = grTransactionRepo.findByHeaderIds(
                context.getCompanyId(), Set.of(headerDTO.getId()))) {
            lines = stream.toList();
        }
        grReceiptExpiryService.validateLines(context, headerDTO, lines, false);
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);

            // Ghi ngày/snapshot cùng đầu phiếu sau khi đã kiểm tra toàn bộ dòng.
            // Chỉ ghi ngày/data/audit/version, tránh ghi đè lượng/giá bằng DTO đọc trước đó.
            grTransactionCustomRepo.updateExpiryFields(connection, context, lines);
            grHeaderCustomRepo.processSaveAll(connection, context, List.of(headerDTO));

            grHeaderRepo.updateTotalAmount(context.getCompanyId(), Set.of(headerDTO.getId()));
            grReceiptExpiryService.record(context, headerDTO, StockLimitHistoryCustomRepo.SAVE);
        } catch (Exception e) {
            log.error("---> {}.updateHeader() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            if (e instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new BusinessException("1997", e.getMessage(), e);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    /**
     * Cho subclass override neu can xu ly them sau khi batch xong.
     */
    protected void postPersist(RequestContext context, Connection connection, RefTransactionResponse<GrTransactionDTO> response) throws Exception {
        // Default: Khong lam gi
    }

}
