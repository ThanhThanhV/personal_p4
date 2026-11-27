package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.integration.PurchasingIdentityResolver;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.dto.request.PrRequest;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.response.PrResponse;
import com.xdp.po.dto.search.PrHeaderSearch;
import com.xdp.po.handler.import_data.ImportHandlerFactory;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.handler.notice.NoticeFactory;
import com.xdp.po.handler.notice.NoticeRequest;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.*;
import com.xdp.po.utils.ApplicationConstants.KeyMapper;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.user.share.UserService;
import com.xdp.workflow.sdk.service.WorkflowApi;
import com.xdp.workflow.sdk.service.WorkflowService;
import com.xdp.po.service.support.WorkflowTxService;
import io.vertx.core.json.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrHeaderService implements IBaseHeaderService<PrHeaderDTO, PrHeaderSearch> {

    final PurchasingIdentityResolver purchasingIdentities;

    final PrHeaderRepo prHeaderRepo;
    final PrTransactionRepo prTransactionRepo;
    final PoTransactionRepo poTransactionRepo;

    final SupportService supportService;
    final EntityReferenceResolver entityReferenceResolver;
    final WorkflowService workflowService;
    final WorkflowTxService workflowTxService;
    final WorkflowApi workflowApi;
    final UserService userService;
    final NoticeFailureLogService noticeFailureLogService;

    protected TransactionProcessor getTransactionProcessor() {
        return StaticContextAccessor.getBean(TransactionProcessor.class);
    }

    protected PrTransactionService getPrTransactionService() {
        return StaticContextAccessor.getBean(PrTransactionService.class);
    }

    protected FmHandlerRegistry getFmHandlerRegistry() {
        return StaticContextAccessor.getBean(FmHandlerRegistry.class);
    }

    private ImportHandlerFactory<PrHeaderDTO> getImportHandlerFactory() {
        return StaticContextAccessor.getBean(ImportHandlerFactory.class);
    }

    protected NoticeFactory getNoticeFactory() {
        return StaticContextAccessor.getBean(NoticeFactory.class);
    }

    @Transactional
    public Map<String, Object> adjustPurchaseType(RequestContext context, Long id, String purchaseType) {
        PrHeader entity = prHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));
        if (StringUtils.isBlank(purchaseType)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }
        ApplicationConstants.PurchaseType type = ApplicationConstants.PurchaseType.fromValue(purchaseType.trim());

        entity.setPurchaseType(type.getValue());
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());
        prHeaderRepo.save(entity);

        log.info(
                "---> PrHeaderService.adjustPurchaseType() ---> Updated [companyId={}, requester={}, id={}, purchaseType={}]",
                context.getCompanyId(), context.getRequester(), id, type.getValue()
        );
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", id);
        response.put("type", ApplicationConstants.WorkflowRootType.PR.name());
        response.put("purchaseType", type.getValue());
        return response;
    }

    /** PR da tu choi / huy / het han: khong con la nguon cung (MRP). */
    static final Set<Integer> PR_CLOSED_STATUSES = Set.of(
            ApplicationConstants.STATUS_REJECTED, ApplicationConstants.STATUS_CANCELLED, ApplicationConstants.STATUS_EXPIRED);

    /** Dong PR con mo theo danh sach ma hang (MRP) - xem PrTransactionRepo.findOpenRequisitionByItemIds. */
    @Transactional(readOnly = true)
    public List<com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO> getOpenRequisitionByItemCodes(RequestContext context, Set<String> itemCodes) {
        if (ObjectUtils.isEmpty(itemCodes)) {
            return List.of();
        }
        Set<Long> itemIds = entityReferenceResolver.resolveItemIdsByCodes(context, itemCodes);
        if (itemIds.isEmpty()) {
            return List.of();
        }
        List<com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO> list;
        try (Stream<com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO> stream =
                     prTransactionRepo.findOpenRequisitionByItemIds(context.getCompanyId(), itemIds, PR_CLOSED_STATUSES)) {
            list = stream.toList();
        }
        entityReferenceResolver.resolvePrOpenRequisitions(context, list);
        return list;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrHeaderDTO> getList(RequestContext context, PrHeaderSearch search) {
        return prHeaderRepo.getList(context.getCompanyId(), search.getKeyword(), search.getSupplier(), search.getStatus(), search.isRemainingStock()).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrHeaderDTO> export(RequestContext context, PrHeaderSearch search) {
        final Long cid = context.getCompanyId();
        final String uid = context.getRequester();

        List<PrHeaderDTO> headers;
        Set<Long> headerIds = search.getIds();

        if (ObjectUtils.isNotEmpty(headerIds)) {
            headers = prHeaderRepo.getByIds(cid, headerIds).toList();
        } else {
            if (search.getStatusWork() == -1) {
                headers = prHeaderRepo.listAll(purchasingIdentities.access(context),
                        cid, uid,
                        search.getKeyword(), search.getTypes(),
                        search.getCode(), search.getName(),
                        search.getFromRequestDate(), search.getToRequestDate(), search.getRequestStatus(),
                        search.getCreators(), search.getStatuses()
                ).map(PrHeaderDTO::toDTO).toList();
            } else {
                headers = prHeaderRepo.listWithTask(
                        cid, uid,
                        search.getKeyword(), search.getTypes(),
                        search.getCode(), search.getName(),
                        search.getFromRequestDate(), search.getToRequestDate(), search.getRequestStatus(),
                        search.getCreators(), search.getStatuses(), search.getStatusWork()
                ).map(PrHeaderDTO::toDTO).toList();
            }

            headerIds = headers.stream()
                    .map(PrHeaderDTO::getId)
                    .collect(Collectors.toSet());
        }

        if (ObjectUtils.isEmpty(headerIds)) {
            return headers;
        }

        // Lay du lieu va convert
        List<PrTransactionDTO> transactionDTOs = getPrTransactionService().findByHeaderIds(context, headerIds).toList();
        getPrTransactionService().processBindData(context, transactionDTOs);

        // Lay transaction theo headerId
        Map<Long, List<PrTransactionDTO>> transactionByHeaderId = transactionDTOs
                .stream()
                .collect(Collectors.groupingBy(PrTransactionDTO::getHeaderId));

        // Gan transaction vao header
        headers.forEach(h -> h.setTransactions(transactionByHeaderId.getOrDefault(h.getId(), Collections.emptyList())));
        return headers;
    }

    @Override
    @Transactional(readOnly = true)
    public PrHeaderDTO getById(RequestContext context, Long id) {
        PrHeaderDTO dto = prHeaderRepo.getById(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeaderDTO.class, id));
        dto.buildConfigWorkflow();
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public PrHeaderDTO getByCode(RequestContext context, String code) {
        return prHeaderRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(PrHeaderDTO.class, code));
    }

    @Override
    public TaskCountResponse countTask(RequestContext context) {
        return prHeaderRepo.countTaskSummary(purchasingIdentities.access(context), context.getCompanyId(), context.getRequester());
    }

    @Transactional
    public PrHeader create(RequestContext context, PrHeaderDTO dto) {
        validate(dto);
        dto.setCode(generateCode(context, dto));
        PrHeader entity = PrHeader.of(context, dto);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getRequestDate());

        return prHeaderRepo.save(entity);
    }

    @Transactional
    public PrHeader update(RequestContext context, Long id, PrHeaderDTO dto) {
        PrHeader entity = findById(context, id);
        validate(dto, entity);
        entity.update(context, dto);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getRequestDate());

        return prHeaderRepo.save(entity);
    }

    @Transactional
    public PrResponse createV2(RequestContext context, PrRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getHeader())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        PrHeaderDTO dto = request.getHeader();
        dto.init(context);
        dto.setCode(generateCode(context, dto));

        validate(dto);

        Map<Long, List<InfoMessageDTO>> infoMessages = getTransactionProcessor().process(
                context,
                ApplicationConstants.BusinessType.PR.getValue(),
                dto,
                request.getItem()
        );

        return new PrResponse().buildInfoResponse(dto, infoMessages);
    }

    @Transactional
    public PrResponse updateV2(RequestContext context, Long id, PrRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getHeader())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        PrHeaderDTO exists = getById(context, id);
        PrHeaderDTO dto = request.getHeader();

        validate(dto, exists);
        exists.update(context, dto);

        Map<Long, List<InfoMessageDTO>> infoMessages = getTransactionProcessor().process(
                context,
                ApplicationConstants.BusinessType.PR.getValue(),
                exists,
                request.getItem()
        );

        return new PrResponse().buildInfoResponse(exists, infoMessages);
    }

    /*@Transactional
    public PrHeader disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }*/

    /*@Transactional
    public PrHeader enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }*/

    @Transactional
    public PrHeader changeStatus(RequestContext context, Long id, Integer status) {
        PrHeader entity = findById(context, id);
        entity.changeStatus(context, status);
        return prHeaderRepo.save(entity);
    }

    @Transactional(readOnly = true)
    public PrHeader findById(RequestContext context, Long id) {
        return prHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));
    }

    @Transactional(readOnly = true)
    public PrHeader findByCode(RequestContext context, String code) {
        return prHeaderRepo.findByCompanyIdAndCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, code));
    }

    @Transactional(readOnly = true)
    public List<PrHeaderDTO> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<PrHeaderDTO> stream = prHeaderRepo.getByIds(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public Page<PrHeaderDTO> search(RequestContext context, PrHeaderSearch search, Pageable pageable) {
        if (search.getStatusWork() == -1) {
            return prHeaderRepo.searchAll(purchasingIdentities.access(context),
                    context.getCompanyId(),
                    context.getRequester(),
                    search.getKeyword(),
                    search.getTypes(),
                    search.getCode(),
                    search.getName(),
                    search.getFromRequestDate(),
                    search.getToRequestDate(),
                    search.getRequestStatus(),
                    search.getCreators(),
                    search.getStatuses(),
                    pageable
            ).map(PrHeaderDTO::toDTO);
        }
        return prHeaderRepo.searchWithTask(
                context.getCompanyId(),
                context.getRequester(),
                search.getKeyword(),
                search.getTypes(),
                search.getCode(),
                search.getName(),
                search.getFromRequestDate(),
                search.getToRequestDate(),
                search.getRequestStatus(),
                search.getCreators(),
                search.getStatuses(),
                search.getStatusWork(),
                pageable
        ).map(PrHeaderDTO::toDTO);
    }

    @Transactional(readOnly = true)
    public Page<PrHeader> searchForRef(
            RequestContext context, String keyword,
            String siteCode, Long purOrgId,
            boolean remainingStock, Pageable pageable
    ) {
        keyword = StringUtils.isNotBlank(keyword) ? keyword : "#";
        Long siteId = entityReferenceResolver.resolveSiteFilterId(context, siteCode, -1L);
        return prHeaderRepo.searchForRef(purchasingIdentities.access(context, -1L, purOrgId),
                context.getCompanyId(),
                context.getRequester(),
                keyword,
                siteId,
                remainingStock,
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<PrHeaderDTO> searchBy(RequestContext context, PrHeaderSearch search, Pageable pageable) {
        Page<PrHeaderDTO> page = prHeaderRepo.searchBy(purchasingIdentities.access(context, search.getPurGroupId(), search.getPurOrgId()),
                context.getCompanyId(),
                context.getRequester(),
                search.getKeyword(),
                search.getTypes(),
                search.getFromRequestDate(),
                search.getToRequestDate(),
                search.isRemainingStock(),
                search.getPurGroupId(),
                search.getPurOrgId(),
                pageable
        ).map(PrHeaderDTO::toDTO);

        if (page.isEmpty()) {
            return Page.empty(pageable);
        }

        // Gom header
        Map<Long, PrHeaderDTO> headerMap = page.getContent()
                .stream()
                .collect(Collectors.toMap(PrHeaderDTO::getId, Function.identity()));

        // Lay danh sach giao dich
        List<PrTransactionDTO> allTransactions = getPrTransactionService().listByHeaderIds(
                context.getCompanyId(),
                headerMap.keySet(),
                search.isRemainingStock()
        );

        getPrTransactionService().processBindData(context, allTransactions);

        // Group
        Map<Long, List<PrTransactionDTO>> group = allTransactions.stream()
                .collect(Collectors.groupingBy(PrTransactionDTO::getHeaderId));

        List<PrHeaderDTO> results = page.getContent().stream()
                .peek(header -> header.setPrTransactionDTOs(group.get(header.getId())))
                .toList();

        return new PageImpl<>(results, pageable, page.getTotalElements());
    }

    @Transactional
    public PrHeader clone(RequestContext context, Long id) {
        PrHeader entity = findById(context, id);

        // Clone du lieu Header
        PrHeader cloneHeader = PrHeader.clone(context, entity);
        cloneHeader.setCode(generateCode(context, null));

        // Clone du lieu transaction
        List<PrTransaction> cloneTransactions =
                prTransactionRepo.findByCompanyIdAndHeaderId(context.getCompanyId(), id)
                        .map(transaction -> PrTransaction.clone(context, cloneHeader, transaction))
                        .toList();

        // Tong tien
        BigDecimal totalAmount = cloneTransactions.stream()
                .map(PrTransaction::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Gan tien cho Header
        cloneHeader.setTotalAmount(totalAmount);

        // Luu du lieu
        prHeaderRepo.save(cloneHeader);
        if (ObjectUtils.isNotEmpty(cloneTransactions)) {
            prTransactionRepo.saveAll(cloneTransactions);
        }

        return cloneHeader;
    }

    @Transactional
    public ImportResult importData(RequestContext context, ImportRequest<PrHeaderDTO> request) {
        return getImportHandlerFactory().importData(context, request);
    }

    @Transactional
    public PrHeader closeData(RequestContext context, Long id) {
        PrHeader entity = prHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));

        // Validate
        ValidateUtils.validateStatusClose(ApplicationConstants.BusinessType.PR.getValue(), entity.getRequestStatus(), entity.getStatus());

        try {
            getFmHandlerRegistry().closeData(context, ApplicationConstants.BusinessType.PR.getValue(), entity.getCode());
        } catch (Exception e) {
            log.error("--- PoHeaderService.closeData() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(ApplicationConstants.ValidationCode.error_fm_service, e.getMessage());
        }

        // Update state sau khi close
        entity.updateRequestStatus(context);
        prHeaderRepo.save(entity);

        return entity;
    }

    @Transactional
    public void syncCloseDataWithFM(RequestContext context) {
        // Ngay hien tai, job chay luc 00:00 hom sau
        ZoneId zoneId = ZoneId.systemDefault();

        LocalDate yesterday = Instant.now()
                .atZone(zoneId)
                .toLocalDate()
                .minusDays(1);

        // Dau ngay cua ngay hom qua
        Instant dueDate = yesterday
                .atStartOfDay(zoneId)
                .toInstant();

        log.info("---> PrHeaderService.syncCloseDataWithFM() ---> DueDate: {}", dueDate);

        List<PrHeader> headers = prHeaderRepo.getListByDueDate(context.getCompanyId(), dueDate).toList();

        log.info("---> PrHeaderService.syncCloseDataWithFM() ---> List Headers Size: {}", headers.size());

        if (ObjectUtils.isEmpty(headers)) {
            return;
        }

        headers.forEach(header -> {
            getFmHandlerRegistry().closeData(
                    context,
                    ApplicationConstants.BusinessType.PR.getValue(),
                    header.getCode()
            );
            // Update state sau khi close
            header.updateRequestStatus(context);
        });

        prHeaderRepo.saveAll(headers);
    }

    @Transactional
    public FMResponse checkDataFM(RequestContext context, Long id) {
        return getFmHandlerRegistry().checkData(context, ApplicationConstants.BusinessType.PR.getValue(), id);
    }

    /*@Transactional
    public FMResponse startRequest(RequestContext context, Long id) {
        Integer processStatus = ApplicationConstants.STATUS_PENDING;

        // 1. Lay entity
        PrHeader entity = prHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));

        // 2. Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getRequestDate());

        // 3.1. Validate
        ValidateUtils.validateStatus(entity.getStatus());

        // 3.2. Validate ton tai transaction khong?
        validateHasTransaction(context, id);

        // 4. Lay ten entityName
        String entityName = StringUtils.toEntityName(PrHeader.class);

        // 5. Workflow config
        WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, null);

        log.info("---> PrHeaderService.startRequest() ---> workflowCode: {}, entityName: {}",
                workflowConfig.getWorkflowCode(), entityName);

        FMResponse fmResponse;

        try {
            // ---- 1) Goi createData() truoc
            fmResponse = getFmHandlerRegistry().createData(
                    context,
                    ApplicationConstants.BusinessType.PR.getValue(),
                    id,
                    processStatus
            );

            // ---- 2) Neu createData OK -> goi startRequest()
            try {
                // Convert du lieu
                Map<String, Object> data = BeanMapUtils.toSnakeCaseMap(entity);
                data.put("root_id", entity.getId());
                data.put("total_amount_value", MoneyUtils.format(entity.getTotalAmount()));
                data.put("total_amount_text", MoneyUtils.toVietnameseWords(entity.getTotalAmount()));

                *//*PrHeader result = workflowService.startRequest(
                        entity,
                        context.getCompanyId(),
                        context.getRequester(),
                        entityName,
                        null,
                        workflowConfig.getWorkflowCode(),
                        entity.getName(),
                        // data,
                        context.getLocale()
                );*//*

                entity.setStatus(processStatus);
                prHeaderRepo.save(entity);

            } catch (Exception workflowEx) {
                // ---- 3) startRequest loi -> rollback createData
                log.error("---> startRequest() ---> FAILED ---> rollback createData via deleteData()");
                try {
                    getFmHandlerRegistry().deleteData(context, ApplicationConstants.BusinessType.PR.getValue(), id);
                } catch (Exception deleteEx) {
                    log.error("---> deleteData() ---> FAILED: {}", deleteEx.getMessage(), deleteEx);
                }
                throw workflowEx;
            }
            return fmResponse;
        } catch (Exception e) {
            log.error("---> PrHeaderService.startRequest() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(e.getMessage());
        }
    }*/

    @Transactional(rollbackFor = Exception.class)
    public FMResponse startRequest(RequestContext context, Long id) {
        return startRequest(context, id, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public FMResponse sendRequestWithoutWorkflow(RequestContext context, Long id) {
        return startRequest(context, id, false);
    }

    private FMResponse startRequest(RequestContext context, Long id, boolean startWorkflow) {
        Integer processStatus = ApplicationConstants.STATUS_PENDING;

        // 1. Lay entity
        PrHeader entity = prHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));

        // 2. Kiem tra chan ky
        supportService.checkIsOpenPeriod(
                context,
                ApplicationConstants.MODULE_ID.PO,
                entity.getRequestDate()
        );

        // 3.1. Validate
        ValidateUtils.validateStatus(entity.getStatus());

        // 3.2. Validate ton tai transaction va chan trung san pham cung nha may/kho/vi tri
        List<PrTransaction> prTransactions;
        try (Stream<PrTransaction> stream = prTransactionRepo.findByCompanyIdAndHeaderId(context.getCompanyId(), id)) {
            prTransactions = stream.toList();
        }
        if (ObjectUtils.isEmpty(prTransactions)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_transaction);
        }
        DuplicateItemStorageValidator.validatePrEntities(prTransactions, context, entityReferenceResolver);

        // 4. Lay ten entityName
        String entityName = StringUtils.toEntityName(PrHeader.class);

        FMResponse fmResponse;

        boolean fmCreated;

        // 1. FM createData
        try {
            fmResponse = getFmHandlerRegistry().createData(
                    context,
                    ApplicationConstants.BusinessType.PR.getValue(),
                    id,
                    processStatus
            );

            fmCreated = true;
        } catch (Exception ex) {
            // The remote call may have succeeded before a timeout/transport error.
            rollbackFm(context, id, true);
            log.error("---> Create FM FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 2. Update all local data before starting the external workflow.
        try {
            entity.setStatus(processStatus);
            prHeaderRepo.saveAndFlush(entity);
            prTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
        } catch (Exception ex) {
            rollbackFm(context, id, fmCreated);

            log.error("---> Update PR Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 3. Workflow is deliberately the final side effect. If it fails, the
        // database transaction rolls back and the previously created FM data is compensated.
        if (startWorkflow) {
            try {
                Map<String, Object> variables = MapUtils.processMapperData(
                        JsonObject.mapFrom(entity).getMap()
                );
                variables.put("root_id", entity.getId());
                variables.put("total_amount_value", MoneyUtils.format(entity.getTotalAmount()));
                variables.put("total_amount_text", MoneyUtils.toVietnameseWords(entity.getTotalAmount()));

                workflowService.startRequest(
                        context,
                        entity.getId(),
                        entityName,
                        ApplicationConstants.WorkflowRootType.PR.name(),
                        entity.getName(),
                        variables
                );
            } catch (Exception ex) {
                // Compensate a possibly-created remote workflow (for example on timeout).
                rollbackWorkflow(context, entity, entityName, true);
                rollbackFm(context, id, fmCreated);
                log.error("---> Start Workflow FAILED: {}", ex.getMessage(), ex);
                throw new BusinessException(ex.getMessage());
            }
        }

        return fmResponse;
    }

    private void rollbackFm(
            RequestContext context,
            Long id,
            boolean fmCreated
    ) {
        if (!fmCreated) {
            return;
        }

        try {
            getFmHandlerRegistry().deleteData(
                    context,
                    ApplicationConstants.BusinessType.PR.getValue(),
                    id
            );
        } catch (Exception ex) {
            log.error("---> Rollback FM FAILED: {}", ex.getMessage(), ex);
        }
    }

    private void rollbackWorkflow(
            RequestContext context,
            PrHeader entity,
            String entityName,
            boolean workflowStarted
    ) {
        if (!workflowStarted) {
            return;
        }

        try {
            workflowService.cancelRequest(
                    context,
                    entity.getId(),
                    entityName,
                    ApplicationConstants.WorkflowRootType.PR.name()
            );
        } catch (Exception ex) {
            log.error("---> Rollback Workflow FAILED: {}", ex.getMessage(), ex);
        }
    }

    /*@Transactional
    public FMResponse cancelRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Integer processStatus = Optional.ofNullable(status).orElse(ApplicationConstants.STATUS_CANCELLED);

        // Validate trang thai
        ValidateUtils.validateStatusCancel(processStatus);

        // 1. Lay entity
        PrHeader entity = prHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        try {
            // 2. Neu NEW → update truc tiep khong can qua workflow
            if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
                entity.setStatus(processStatus);
                prHeaderRepo.save(entity);
                return null;
            }

            // 3. Workflow cancel
            // PrHeader result = workflowService.cancelRequest(entity, context.getCompanyId(), context.getRequester());

            entity.setStatus(processStatus);
            prHeaderRepo.save(entity);

            // 4. FM Handler (success)
            return getFmHandlerRegistry().changeStatusData(
                    context,
                    ApplicationConstants.BusinessType.PR.getValue(),
                    rootId,
                    processStatus
            );
        } catch (Exception e) {
            log.error("---> PrHeaderService.cancelRequest() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(e);
        }
    }*/

    @Transactional
    public FMResponse cancelRequest(RequestContext context, Integer status, WorkflowRequest request) {
        return cancelRequest(context, status, request, true);
    }

    private FMResponse cancelRequest(
            RequestContext context,
            Integer status,
            WorkflowRequest request,
            boolean cancelWorkflow
    ) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Integer processStatus = Optional.ofNullable(status).orElse(ApplicationConstants.STATUS_CANCELLED);

        ValidateUtils.validateStatusCancel(processStatus);

        PrHeader entity = prHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        Integer prevStatus = entity.getStatus();

        validateNoActivePoReference(context, entity);

        // 1. Neu NEW → update truc tiep khong can qua workflow
        if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
            try {
                entity.setStatus(processStatus);
                prHeaderRepo.save(entity);
                prTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
                return null;
            } catch (Exception ex) {
                log.error("---> Cancel PR NEW FAILED: {}", ex.getMessage(), ex);
                throw new BusinessException(ex.getMessage());
            }
        }

        String entityName = StringUtils.toEntityName(PrHeader.class);

        // 2. Workflow cancel
        if (cancelWorkflow) {
            try {
                workflowTxService.cancelRequest(
                    context,
                    entity.getId(),
                    entityName,
                    ApplicationConstants.WorkflowRootType.PR.name()
            );
            } catch (Exception ex) {
                log.error("---> Workflow Cancel FAILED: {}", ex.getMessage(), ex);
                if (!ex.getMessage().contains("process-instance-not-found")) {
                    throw new BusinessException(ex.getMessage());
                }
            }
        }

        // 3. Update PR status
        try {
            entity.setStatus(processStatus);
            prHeaderRepo.save(entity);
            prTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), processStatus);
        } catch (Exception ex) {
            log.error("---> Update PR Cancel Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 4. FM Handler change status
        try {
            return getFmHandlerRegistry().changeStatusData(
                    context,
                    ApplicationConstants.BusinessType.PR.getValue(),
                    rootId,
                    processStatus
            );
        } catch (Exception ex) {
            log.error("---> FM Change Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }
    }

    @Transactional
    public FMResponse cancelSupportRequest(RequestContext context, WorkflowRequest request) {
        return cancelSupportRequest(context, request, true);
    }

    @Transactional
    public FMResponse cancelSupportRequest(
            RequestContext context,
            WorkflowRequest request,
            boolean cancelWorkflow
    ) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        PrHeader entity = prHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));
        validateSupportCancellationStatus(entity.getStatus());
        return cancelRequest(context, ApplicationConstants.STATUS_CANCELLED, request, cancelWorkflow);
    }

    private void validateSupportCancellationStatus(Integer status) {
        if (!Set.of(ApplicationConstants.STATUS_APPROVED, ApplicationConstants.STATUS_PENDING).contains(status)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_support_state);
        }
    }

    private void validateNoActivePoReference(RequestContext context, PrHeader entity) {
        Set<Long> transactionIds;
        try (Stream<PrTransaction> transactions = prTransactionRepo.findByCompanyIdAndHeaderId(
                context.getCompanyId(), entity.getId()
        )) {
            transactionIds = transactions
                    .map(PrTransaction::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
        }

        if (!transactionIds.isEmpty()
                && poTransactionRepo.existsActiveReferenceToPr(
                context.getCompanyId(), transactionIds, entity.getCode()
        )) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        ValidateUtils.validateInput(rootId);

        // 1. Lay entity
        PrHeader entity = prHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        // Integer prevStatus = entity.getStatus();

        try {
            // 2. Kiem tra chan ky
            supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getRequestDate());

            // 3. Update status & state
            entity.setStatus(status);
            prHeaderRepo.save(entity);
            prTransactionRepo.updateStatus(context.getCompanyId(), entity.getId(), status);

            // 4. Success → FM Handler
            try {
                getFmHandlerRegistry().changeStatusData(
                        context,
                        ApplicationConstants.BusinessType.PR.getValue(),
                        rootId,
                        status
                );
            } catch (Exception e) {
                log.error("---> PrHeaderService.finishRequest() ---> FM changeStatusData() ---> Error: {}", e.getMessage());
            }

            // 5. Chi gui thong bao sau commit; loi thong bao khong rollback phe duyet.
            notifyForPrAfterCommit(context, entity);
        } catch (Exception e) {
            log.error("---> PrHeaderService.finishRequest() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(e);
        }
    }

    private void notifyForPrAfterCommit(RequestContext context, PrHeader entity) {
        Runnable notify = () -> {
            try {
                notifyForPrWithCreateBy(context, entity);
            } catch (Exception error) {
                noticeFailureLogService.logFailure(context, entity.getCode(),
                        ApplicationConstants.WorkflowRootType.PR.name(),
                        "PrHeaderService.finishRequest.notifyForPrWithCreateBy(rootId=" + entity.getId() + ")",
                        error);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    notify.run();
                }
            });
        } else {
            notify.run();
        }
    }

    private void validate(PrHeaderDTO dto) {
        validateRequired(dto);
    }

    private void validate(PrHeaderDTO dto, PrHeader entity) {
        validateRequired(dto);

        if (ObjectUtils.isNotEmpty(entity)) {
            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_change_code);
            }
        }
    }

    private void validate(PrHeaderDTO dto, PrHeaderDTO exits) {
        validateRequired(dto);

        if (ObjectUtils.isNotEmpty(exits)) {
            if (!Objects.equals(dto.getCode(), exits.getCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_change_code);
            }
        }
    }

    private void validateRequired(PrHeaderDTO dto) {
        if (ObjectUtils.isEmpty(dto.getOrgId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_org_id);
        }
        if (ObjectUtils.isEmpty(dto.getType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_type);
        }
        /*if (ObjectUtils.isEmpty(dto.getTransType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_type);
        }*/
        if (ObjectUtils.isEmpty(dto.getCurrency())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(dto.getExchangeRate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_exchange_rate);
        }
        /*if (ObjectUtils.isEmpty(dto.getReferType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_refer_type);
        }*/
        /*if (ObjectUtils.isEmpty(dto.getReferNo())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_refer_no);
        }*/
        if (ObjectUtils.isEmpty(dto.getRequestDate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_request_date);
        }
    }

    public String generateCode(RequestContext context, PrHeaderDTO dto) {
        return supportService.generateCode(context, ApplicationConstants.EntityType.pr_header);
    }

    private void validateHasTransaction(RequestContext context, Long headerId) {
        boolean exists = prTransactionRepo
                .findByCompanyIdAndHeaderId(context.getCompanyId(), headerId)
                .findAny()
                .isPresent();

        if (!exists) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_transaction);
        }
    }

    @Transactional(readOnly = true)
    public void testNotify(RequestContext context, Long id) {
        PrHeader entity = prHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));
        // Send
        notifyForPrWithCreateBy(context, entity);
    }

    @Transactional(readOnly = true)
    public void notifyForPrWithCreateBy(RequestContext context, PrHeader entity) {
        Map<String, Object> data = BeanMapUtils.toSnakeCaseMap(entity);
        data.put("root_id", entity.getId());
        data.put("total_amount_value", MoneyUtils.format(entity.getTotalAmount()));
        data.put("total_amount_text", MoneyUtils.toVietnameseWords(entity.getTotalAmount()));
        data.put("created_by", entity.getCreateBy());

        // 1. Lấy lịch sử workflow & người duyệt cuối
        String entityName = StringUtils.toEntityName(PrHeader.class);
        List<Map<String, Object>> workflowApiHistoryByApps = workflowApi.getHistoryByApp(
                context, entity.getId(), entityName, ApplicationConstants.WorkflowRootType.PR.name()
        );
        Map<String, Object> workflow = ObjectUtils.isNotEmpty(workflowApiHistoryByApps) ? workflowApiHistoryByApps.getLast() : null;
        String lastApproved = MapUtils.getLatestApproved(workflow);
        data.put("last_approved", lastApproved);

        // 2. Gom danh sách ID user để truy vấn thông tin (dùng Varargs chuẩn)
        List<String> userIdsToFetch = Stream.of(lastApproved, entity.getCreateBy())
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Map<String, Map<String, Object>> userInfoMap = null;
        if (ObjectUtils.isNotEmpty(userIdsToFetch)) {
            try {
                // Chuyển List thành mảng String[] để truyền vào varargs String... users
                userInfoMap = userService.getUserInfo(
                        context.getCompanyId(),
                        userIdsToFetch.toArray(new String[0])
                );
            } catch (Exception e) {
                noticeFailureLogService.logFailure(context, entity.getCode(),
                        ApplicationConstants.WorkflowRootType.PR.name(),
                        "PrHeaderService.notifyForPrWithCreateBy.getUserInfo", e);
            }
        }

        // 3. Lấy fullName chuẩn xác theo ID từng người
        String lastedUserApprovedName = Optional.ofNullable(userInfoMap)
                .map(map -> map.get(lastApproved))
                .map(userMap -> (String) userMap.get("fullName"))
                .orElse(null);

        String createdByName = Optional.ofNullable(userInfoMap)
                .map(map -> map.get(entity.getCreateBy()))
                .map(userMap -> (String) userMap.get("fullName"))
                .orElse(null);

        // Đưa tên 2 người vào map data
        data.put("lasted_user_approved", lastedUserApprovedName);
        data.put("created_by_name", createdByName);

        // 4. Gom danh sách nhận thông báo (involves)
        Set<String> involves = Stream.of(entity.getCreateBy())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // 5. Build dữ liệu thông báo
        NoticeRequest request = NoticeRequest.build(
                ApplicationConstants.Entity.pr_header.getValue(), "WF_TASK", "close", data, involves
        );

        // 6. Gửi thông báo
        getNoticeFactory().send(
                context,
                request,
                Set.of(KeyMapper.web.getKey(), KeyMapper.email.getKey())
        );
    }
}
