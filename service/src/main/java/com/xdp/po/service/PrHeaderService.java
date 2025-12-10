package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.PrHeaderSearch;
import com.xdp.po.integration.fm.FMResponse;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.model.WorkflowConfig;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.StringUtils;
import com.xdp.po.utils.ValidateUtils;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrHeaderService implements IBaseHeaderService<PrHeaderDTO, PrHeaderSearch> {

    final PrHeaderRepo prHeaderRepo;
    final PrTransactionRepo prTransactionRepo;

    final SupportService supportService;
    final WorkflowConfigService workflowConfigService;
    final WorkflowService<PrHeader> workflowService;

    protected PrTransactionService getPrTransactionService() {
        return StaticContextAccessor.getBean(PrTransactionService.class);
    }

    protected FmHandlerRegistry getFmHandlerRegistry() {
        return StaticContextAccessor.getBean(FmHandlerRegistry.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PrHeaderDTO> getList(RequestContext context, PrHeaderSearch search) {
        return prHeaderRepo.getList(context.getCompanyId(), search.getKeyword(), search.getSupplier(), search.getStatus(), search.isRemainingStock()).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PrHeaderDTO getById(RequestContext context, Long id) {
        return prHeaderRepo.getById(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeaderDTO.class, id));
    }

    @Override
    @Transactional(readOnly = true)
    public PrHeaderDTO getByCode(RequestContext context, String code) {
        return prHeaderRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(PrHeaderDTO.class, code));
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
    public PrHeader disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public PrHeader enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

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
    public Stream<PrHeaderDTO> getByIds(RequestContext context, Set<Long> ids) {
        return prHeaderRepo.getByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public Page<PrHeader> search(RequestContext context, PrHeaderSearch search, Pageable pageable) {
        return prHeaderRepo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getTypes(),
                search.getCode(),
                search.getName(),
                search.getFromRequestDate(),
                search.getToRequestDate(),
                search.getFromPromiseDate(),
                search.getToPromiseDate(),
                search.getStatuses(),
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<PrHeader> searchForRef(
            RequestContext context, String keyword, Long siteId,
            boolean remainingStock, Pageable pageable
    ) {
        keyword = Optional.ofNullable(keyword).orElse("#");
        return prHeaderRepo.searchForRef(
                context.getCompanyId(),
                keyword,
                siteId,
                remainingStock,
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<PrHeaderDTO> searchBy(RequestContext context, PrHeaderSearch search, Pageable pageable) {
        Page<PrHeaderDTO> page = prHeaderRepo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getTypes(),
                search.getFromRequestDate(),
                search.getToRequestDate(),
                search.getFromPromiseDate(),
                search.getToPromiseDate(),
                search.isRemainingStock(),
                pageable
        );

        if (page.isEmpty()) {
            return Page.empty(pageable);
        }

        // Gom header
        Map<Long, PrHeaderDTO> headerMap = page.getContent()
                .stream()
                .collect(Collectors.toMap(PrHeaderDTO::getId, Function.identity()));

        // Lay danh sach giao dich
        List<PrTransactionDTO> allTransactions = prTransactionRepo.getPrTransactionDTOsBy(
                context.getCompanyId(),
                headerMap.keySet(),
                search.isRemainingStock()
        ).toList();

        getPrTransactionService().processBindData(context, allTransactions);

        // Group
        Map<Long, List<PrTransactionDTO>> group = allTransactions.stream()
                .collect(Collectors.groupingBy(PrTransactionDTO::getHeaderId));

        List<PrHeaderDTO> results = page.getContent().stream()
                .peek(header -> header.setPrTransactionDTOs(group.get(header.getId())))
                .toList();

        return new PageImpl<>(results, pageable, page.getTotalElements());
    }

    /*@Transactional
    public void calculateTotalAmount(RequestContext context, PrHeader header, Set<Long> ignoreTransactionIds) {
        if (ObjectUtils.isEmpty(header)) {
            return;
        }

        BigDecimal totalAmount = prTransactionRepo
                .getPrTransactionBy(context.getCompanyId(), header.getId(), ignoreTransactionIds)
                .map(PrTransaction::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);


        header.setTotalAmount(totalAmount);
        header.setBaseAmount(totalAmount.multiply(BigDecimal.valueOf(header.getExchangeRate())));
        prHeaderRepo.save(header);
    }*/

    @Transactional
    public void closeData(RequestContext context, Long id) {
        PrHeader entity = prHeaderRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));

        if (Objects.equals(entity.getRequestStatus(), ApplicationConstants.StatusCompleted.CLOSE.getValue())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_exists_close);
        }

        try {
            getFmHandlerRegistry().closeData(context, ApplicationConstants.BusinessType.PR.getValue(), entity.getCode());
        } catch (Exception e) {
            log.error("--- PoHeaderService.closeData() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException("FM-Service: " + e.getMessage());
        }

        // Update state sau khi close
        Date now = new Date();
        entity.setCloseDate(now);
        entity.setModifiedDate(now);
        entity.setUpdateBy(context.getRequester());
        entity.setRequestStatus(ApplicationConstants.StatusCompleted.CLOSE.getValue());

        prHeaderRepo.save(entity);
    }

    @Transactional
    public FMResponse checkDataFM(RequestContext context, Long id) {
        return getFmHandlerRegistry().checkData(context, ApplicationConstants.BusinessType.PR.getValue(), id);
    }

    @Transactional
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
                PrHeader result = workflowService.startRequest(
                        entity,
                        context.getCompanyId(),
                        context.getRequester(),
                        entityName,
                        null,
                        workflowConfig.getWorkflowCode(),
                        entity.getName(),
                        context.getLocale()
                );

                result.setStatus(processStatus);
                prHeaderRepo.save(result);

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
    }

    @Transactional
    public FMResponse cancelRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Integer processStatus = Optional.ofNullable(status).orElse(ApplicationConstants.STATUS_CANCELLED);

        // Validate trang thai
        ValidateUtils.validateStatusCancel(processStatus);

        // 1. Lay entity
        PrHeader rootEntity = prHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        Integer prevStatus = rootEntity.getStatus();

        try {
            // 2. Neu NEW → update truc tiep khong can qua workflow
            if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
                rootEntity.setStatus(processStatus);
                prHeaderRepo.save(rootEntity);
                return null;
            }

            // 3. Workflow cancel
            PrHeader result = workflowService.cancelRequest(
                    rootEntity,
                    context.getCompanyId(),
                    context.getRequester()
            );

            result.setStatus(processStatus);
            prHeaderRepo.save(result);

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
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Long processInstanceId = Optional.ofNullable(request.getProcessInstanceId()).orElse(0L);
        String state = Optional.ofNullable(request.getState()).orElse("");

        validateFinishRequestInput(rootId, processInstanceId);

        // 1. Lay entity
        PrHeader entity = prHeaderRepo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), rootId, processInstanceId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        try {
            // 2. Kiem tra chan ky
            supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, entity.getRequestDate());

            // 3. Update status & state
            entity.setStatus(status);
            if (!ObjectUtils.isEmpty(state)) {
                entity.setState(state);
            }

            prHeaderRepo.save(entity);

            // 4. Success → FM Handler
            getFmHandlerRegistry().changeStatusData(
                    context,
                    ApplicationConstants.BusinessType.PR.getValue(),
                    rootId,
                    status
            );
        } catch (Exception e) {
            log.error("---> PrHeaderService.finishRequest() ---> Error: {}", e.getMessage(), e);
            throw new BusinessException(e);
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getByProcessInstanceId(RequestContext context, Long processId) {
        PrHeader entity = prHeaderRepo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), 0L, processId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, processId));

        Map<String, Object> result = new HashMap<>();
        result.put("id", entity.getId());

        return result;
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

    private void validateFinishRequestInput(Long rootId, Long processInstanceId) {
        if (rootId == 0L && processInstanceId == 0L) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }
    }

}
