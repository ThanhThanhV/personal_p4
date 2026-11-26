package com.xdp.po.handler.transaction.po;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.response.RefTransactionResponse;
import com.xdp.po.factory.PoTransactionExtensionFactory;
import com.xdp.po.handler.transaction.BaseTransactionHandler;
import com.xdp.po.handler.transaction.BusinessHandler;
import com.xdp.po.provider.IPoTransactionExtension;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.custom.PoHeaderCustomRepo;
import com.xdp.po.repository.custom.PoTransactionCustomRepo;
import com.xdp.po.service.PoHeaderService;
import com.xdp.po.service.PoPrAmountUsageService;
import com.xdp.po.service.RefUsageService;
import com.xdp.po.service.base.BaseRefUsageService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.utils.IdCollector;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Component
@FieldDefaults(level = AccessLevel.PROTECTED)
public class PoTransactionHandler extends BaseTransactionHandler<PoHeaderDTO, PoTransactionDTO> {

    final RefUsageService<PrTransactionDTO, PoTransactionDTO> refUsageService;
    final PoHeaderService poHeaderService;
    final PrHeaderRepo prHeaderRepo;
    final PoHeaderRepo poHeaderRepo;
    final PrTransactionRepo prTransactionRepo;
    final PoHeaderCustomRepo poHeaderCustomRepo;
    final PoTransactionRepo poTransactionRepo;
    final PoTransactionCustomRepo poTransactionCustomRepo;
    final EntityReferenceResolver entityReferenceResolver;
    final PoPrAmountUsageService poPrAmountUsageService;
    final PoTransactionExtensionFactory poTransactionExtensionFactory;

    protected PoTransactionBusiness getBusiness() {
        return StaticContextAccessor.getBean(PoTransactionBusiness.class);
    }

    protected PoTransactionHandler(
            RefUsageService<PrTransactionDTO, PoTransactionDTO> refUsageService,
            PoHeaderService poHeaderService,
            PrHeaderRepo prHeaderRepo, PoHeaderRepo poHeaderRepo,
            PrTransactionRepo prTransactionRepo,
            PoHeaderCustomRepo poHeaderCustomRepo,
            PoTransactionRepo poTransactionRepo,
            PoTransactionCustomRepo poTransactionCustomRepo,
            EntityReferenceResolver entityReferenceResolver,
            PoPrAmountUsageService poPrAmountUsageService,
            PoTransactionExtensionFactory poTransactionExtensionFactory
    ) {
        this.refUsageService = refUsageService;
        this.poHeaderService = poHeaderService;
        this.prHeaderRepo = prHeaderRepo;
        this.poHeaderRepo = poHeaderRepo;
        this.prTransactionRepo = prTransactionRepo;
        this.poHeaderCustomRepo = poHeaderCustomRepo;
        this.poTransactionRepo = poTransactionRepo;
        this.poTransactionCustomRepo = poTransactionCustomRepo;
        this.entityReferenceResolver = entityReferenceResolver;
        this.poPrAmountUsageService = poPrAmountUsageService;
        this.poTransactionExtensionFactory = poTransactionExtensionFactory;
    }

    @Override
    protected BusinessHandler<PoHeaderDTO, PoTransactionDTO> getBusinessHandler() {
        return getBusiness();
    }

    @Override
    public List<String> getTypes() {
        return List.of(BusinessType.PO.getValue());
    }

    @Override
    protected void enrichReferences(
            RequestContext context,
            boolean showError,
            PoHeaderDTO headerDTO,
            IdCollector idCollector,
            RefTransactionResponse<PoTransactionDTO> refResponse,
            List<PoTransactionDTO> records,
            Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        if (ObjectUtils.isEmpty(records)) {
            return;
        }

        long start = System.currentTimeMillis();
        log.info("[PoTransactionHandler.enrichReferences] START for headerId: {}, records count: {}", headerDTO.getId(), records.size());

        try {
            long t1 = System.currentTimeMillis();
            entityReferenceResolver.resolvePoTransactionsForSave(context, records);
            log.info("[PoTransactionHandler.enrichReferences] resolvePoTransactionsForSave completed in {}ms", System.currentTimeMillis() - t1);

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

            long t2 = System.currentTimeMillis();
            Set<Long> processIds = records.stream()
                    .map(PoTransactionDTO::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, PoTransactionDTO> poTransactionByMap = new HashMap<>();
            if (ObjectUtils.isNotEmpty(processIds)) {
                try (Stream<PoTransactionDTO> stream = poTransactionRepo.getPoTransactionDTOsBy(
                        context.getCompanyId(), headerDTO.getId(), processIds, Set.of(-1L), -1)) {
                    poTransactionByMap = stream.collect(Collectors.toMap(
                            PoTransactionDTO::getId,
                            transaction -> transaction
                    ));
                }
            }
            refResponse.setTransactionDTOMap(poTransactionByMap);
            log.info("[PoTransactionHandler.enrichReferences] getPoTransactionDTOsBy completed in {}ms", System.currentTimeMillis() - t2);

            long t3 = System.currentTimeMillis();
            Map<String, PrHeaderDTO> prHeaderDTOByMap;
            try (Stream<PrHeaderDTO> stream = prHeaderRepo.getByCodes(context.getCompanyId(), refHeaderCodes)) {
                prHeaderDTOByMap = stream.collect(Collectors.toMap(PrHeaderDTO::getCode, header -> header));
            }
            refResponse.setPrHeaderDTOMap(prHeaderDTOByMap);
            log.info("[PoTransactionHandler.enrichReferences] prHeaderRepo.getByCodes completed in {}ms", System.currentTimeMillis() - t3);

            long t4 = System.currentTimeMillis();
            List<PrTransactionDTO> prTransactionDTOs = new ArrayList<>();
            Map<Long, PrTransactionDTO> prTransactionDTOMap = new HashMap<>();
            try (Stream<PrTransactionDTO> stream = prTransactionRepo.getByIds(context.getCompanyId(), refIds)) {
                stream.forEach(transactionDTO -> {
                    prTransactionDTOs.add(transactionDTO);
                    prTransactionDTOMap.put(transactionDTO.getId(), transactionDTO);
                });
            }
            refResponse.setPrTransactionDTOMap(prTransactionDTOMap);
            log.info("[PoTransactionHandler.enrichReferences] prTransactionRepo.getByIds completed in {}ms", System.currentTimeMillis() - t4);

            // ref_usage (PR-PO) khong con dung de check khong che nua - da chuyen sang
            // po_pr_amount_usage / PoPrToleranceValidationService (xem PoTransactionBusiness.processRecord).
            // poHeaderService.handleRefUsageWithData(...) da duoc override thanh no-op o PoHeaderService,
            // giu nguyen khoi goi duoi day de tham khao neu can rollback.
            // if (ObjectUtils.isEmpty(infoMessages) && ObjectUtils.isNotEmpty(refIds)) {
            //     long t5 = System.currentTimeMillis();
            //     Map<Long, List<InfoMessageDTO>> checkInfoMessages = poHeaderService.handleRefUsageWithData(
            //             context, showError, headerDTO.getCode(), prTransactionDTOs, records,
            //             BaseRefUsageService.ActionType.CHECK
            //     );
            //     if (ObjectUtils.isNotEmpty(checkInfoMessages)) {
            //         infoMessages.putAll(checkInfoMessages);
            //     }
            //     log.info("[PoTransactionHandler.enrichReferences] handleRefUsageWithData completed in {}ms", System.currentTimeMillis() - t5);
            // }

            log.info("[PoTransactionHandler.enrichReferences] FINISHED in {}ms", System.currentTimeMillis() - start);
        } catch (Exception e) {
            log.error("[PoTransactionHandler.enrichReferences] ERROR after {}ms: {}", System.currentTimeMillis() - start, e.getMessage(), e);
            throw e;
        }
    }

    @Override
    protected void validateBeforePersist(
            RequestContext context, PoHeaderDTO headerDTO, TransactionRequest<PoTransactionDTO> request,
            RefTransactionResponse<PoTransactionDTO> refResponse, Map<Long, List<InfoMessageDTO>> infoMessages
    ) {
        List<PoTransactionDTO> existingLines = new ArrayList<>();
        if (headerDTO != null && headerDTO.getId() != null && !headerDTO.isNew()) {
            Set<Long> ignoreIds = new HashSet<>();
            if (ObjectUtils.isNotEmpty(refResponse.getDeleteIds())) ignoreIds.addAll(refResponse.getDeleteIds());
            if (ObjectUtils.isNotEmpty(refResponse.getTransactionDTOMap())) ignoreIds.addAll(refResponse.getTransactionDTOMap().keySet());
            ignoreIds.removeIf(id -> id == null || id <= 0);
            try (Stream<PoTransactionDTO> stream = poTransactionRepo.getPoTransactionDTOsBy(
                    context.getCompanyId(), headerDTO.getId(), ignoreIds.isEmpty() ? Set.of(-1L) : ignoreIds)) {
                stream.forEach(existingLines::add);
            }
        }
        validateDuplicateItemStorage(
                headerDTO != null ? headerDTO.getCode() : null, existingLines, request, refResponse, infoMessages
        );
    }

    @Override
    protected void persistAll(RequestContext context, PoHeaderDTO headerDTO, RefTransactionResponse<PoTransactionDTO> response, Set<Long> deleteIds) {
        List<PoTransactionDTO> transactionDTOs =
                new ArrayList<>(response.getTransactionDTOMap().values());

        applyHeaderToleranceIfChanged(headerDTO, transactionDTOs);

        // Điểm mở rộng cho Stavian (BE Task 2, xem tasks/todo.md trong repo ui-scm-po) — validate
        // trước khi ghi Core, fail-fast nếu extData không hợp lệ. Core tenant: no-op.
        IPoTransactionExtension ext = poTransactionExtensionFactory.get(context.getCompanyId());
        if (ObjectUtils.isNotEmpty(transactionDTOs)) {
            for (PoTransactionDTO transactionDTO : transactionDTOs) {
                Map<String, Object> extData = transactionDTO.getExtData() != null ? transactionDTO.getExtData() : Map.of();
                ext.validate(context, transactionDTO.getId(), headerDTO.getType(), extData);
            }
        }
        // Điểm mở rộng cho Stavian (BE Task 8) — validate CỘNG DỒN qua nhiều dòng trong CÙNG payload
        // (Cam kết mua/Đơn bán hàng), khác ext.validate() ở trên vốn chỉ xét từng dòng độc lập.
        // Core tenant: no-op.
        ext.validateBatch(context, transactionDTOs, deleteIds);

        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                poTransactionCustomRepo.deleteByIds(connection, context, deleteIds);
            }

            if (ObjectUtils.isNotEmpty(transactionDTOs)) {
                poTransactionCustomRepo.processSaveAll(connection, context, transactionDTOs);
            }

            syncRemainingTransactionTolerance(
                    connection,
                    context,
                    headerDTO,
                    response.getTransactionDTOMap().keySet()
            );

            // Tinh tong
            // calculateTotals(poHeaderDTO, transactionDTOs);

            // Luu PrHeader (Khong doc xoa)
            poHeaderCustomRepo.processSaveAll(connection, context, List.of(headerDTO));

            // Xu ly subclass thuc hien them custom save logic
            postPersist(context, connection, response);

            connection.commit();

            // Điểm mở rộng cho Stavian (BE Task 2) — ghi extData mở rộng cấp dòng SAU khi Core đã
            // commit thành công (dùng transaction JPA riêng của StaPoTransactionExtService, không
            // chung connection JDBC thô ở trên). Core tenant: no-op.
            if (ObjectUtils.isNotEmpty(transactionDTOs)) {
                for (PoTransactionDTO transactionDTO : transactionDTOs) {
                    Map<String, Object> extData = transactionDTO.getExtData() != null ? transactionDTO.getExtData() : Map.of();
                    ext.afterSave(context, transactionDTO.getId(), extData);
                }
            }
            // Điểm mở rộng cho Stavian (BE Task 8) — ghi/huỷ ledger ngoài (SO/Contract) cho Cam kết
            // mua/Đơn bán hàng, dùng snapshot đã chụp ở ext.validateBatch() để biết link cũ cần huỷ.
            // Core tenant: no-op.
            ext.afterSaveBatch(context, transactionDTOs, deleteIds);

            // Dong bo bang theo doi gia tri PO vs PR (khong che PO vs PR) - ghi ngay khi luu, ke ca nhap
            syncPoPrAmountUsage(context, headerDTO, transactionDTOs, deleteIds);
        } catch (Exception e) {
            log.error("---> {}.persistAll() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            // Luu InvHeader
            poHeaderRepo.updateTotalAmount(context.getCompanyId(), headerDTO.getId());
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private void syncPoPrAmountUsage(RequestContext context, PoHeaderDTO headerDTO,
                                     List<PoTransactionDTO> transactionDTOs, Set<Long> deleteIds) {
        try {
            if (ObjectUtils.isNotEmpty(deleteIds)) {
                poPrAmountUsageService.removeByPoDetailIds(deleteIds);
            }
            if (ObjectUtils.isNotEmpty(transactionDTOs)) {
                for (PoTransactionDTO transactionDTO : transactionDTOs) {
                    if (ObjectUtils.isEmpty(transactionDTO.getRefId())) {
                        continue;
                    }
                    BigDecimal quantity = Optional.ofNullable(transactionDTO.getQuantity()).orElse(BigDecimal.ZERO);
                    BigDecimal amount = quantity
                            .multiply(Optional.ofNullable(transactionDTO.getUnitCost()).orElse(BigDecimal.ZERO));
                    poPrAmountUsageService.upsert(context, transactionDTO.getRefId(), headerDTO.getId(),
                            transactionDTO.getId(), amount, quantity);
                }
            }
        } catch (Exception e) {
            // Khong lam fail giao dich PO chinh neu dong bo bang theo doi bi loi - chi log de xu ly lai sau
            log.error("---> {}.syncPoPrAmountUsage() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
        }
    }

    // Cap nhap Header
    protected void updateHeader(RequestContext context, PoHeaderDTO headerDTO) {
        DataSource dataSource = null;
        Connection connection = null;
        try {
            dataSource = getDataSource(context);
            connection = DataSourceUtils.getConnection(dataSource);
            connection.setAutoCommit(false);

            // Luu PoHeader
            poHeaderCustomRepo.processSaveAll(connection, context, List.of(headerDTO));
            syncRemainingTransactionTolerance(
                    connection, context, headerDTO, Collections.emptySet());

            connection.commit();
        } catch (Exception e) {
            log.error("---> {}.updateHeader() ---> Catch: {}", this.getClass().getSimpleName(), e.getMessage(), e);
            throw new BusinessException("1997", e.getMessage());
        } finally {
            poHeaderRepo.updateTotalAmount(context.getCompanyId(), headerDTO.getId());
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private void applyHeaderToleranceIfChanged(
            PoHeaderDTO headerDTO,
            List<PoTransactionDTO> transactionDTOs
    ) {
        if (!headerDTO.isReceivingToleranceChanged()) {
            return;
        }
        transactionDTOs.forEach(transaction ->
                transaction.applyReceivingToleranceFromHeader(headerDTO, true));
    }

    private void syncRemainingTransactionTolerance(
            Connection connection,
            RequestContext context,
            PoHeaderDTO headerDTO,
            Set<Long> processedIds
    ) throws Exception {
        if (!headerDTO.isReceivingToleranceChanged()) {
            return;
        }
        int updated = poTransactionCustomRepo.updateReceivingToleranceByHeader(
                connection, context, headerDTO, processedIds);
        log.info(
                "[PoTransactionHandler] Synced receiving tolerance for {} unsubmitted transactions of headerId={}",
                updated, headerDTO.getId()
        );
    }

    /**
     * Cho subclass override neu can xu ly them sau khi batch xong.
     */
    protected void postPersist(RequestContext context, Connection connection, RefTransactionResponse<PoTransactionDTO> response) throws Exception {
        // Default: Khong lam gi
    }

    protected void calculateTotals(PoHeaderDTO headerDTO, List<PoTransactionDTO> transactions) {
        BigDecimal total = transactions.stream()
                .map(PoTransactionDTO::getTotalAmountAfterTax)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        headerDTO.setTotalAmount(total);

        BigDecimal totalAmountBeforeDiscount = transactions.stream()
                .map(PoTransactionDTO::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalDiscount = transactions.stream()
                .map(PoTransactionDTO::getDiscount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalTaxAmount = transactions.stream()
                .map(PoTransactionDTO::getTaxAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalAmountAfterDiscount = totalAmountBeforeDiscount.subtract(totalDiscount);
        BigDecimal totalAmountAfterTax = totalAmountAfterDiscount.add(totalTaxAmount);

        headerDTO.setTotalDiscount(totalDiscount);
        headerDTO.setTotalAmountAfterDiscount(totalAmountAfterDiscount);
        headerDTO.setTotalTaxAmount(totalTaxAmount);
        headerDTO.setTotalAmountAfterTax(totalAmountAfterTax);

        BigDecimal exchangeRate = Optional.ofNullable(headerDTO.getExchangeRate())
                .orElse(BigDecimal.ONE);
        headerDTO.setBaseAmount(total.multiply(exchangeRate));
    }

}
