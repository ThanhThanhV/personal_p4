package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.PrHeaderSearch;
import com.xdp.po.dto.search.PrTransactionSearch;
import com.xdp.po.intergration.fm.FMResponse;
import com.xdp.po.intergration.fm.FmHandlerRegistry;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.model.WorkflowConfig;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.StringUtils;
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
import java.util.regex.Pattern;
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
        return prHeaderRepo.save(entity);
    }

    @Transactional
    public PrHeader update(RequestContext context, Long id, PrHeaderDTO dto) {
        PrHeader entity = findById(context, id);
        validate(dto, entity);
        entity.update(context, dto);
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
    public Page<PrHeaderDTO> searchBy(RequestContext context, PrTransactionSearch search, Pageable pageable) {
        Page<PrHeaderDTO> page = prHeaderRepo.search(context.getCompanyId(), search.isRemainingStock(), pageable);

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

    @Transactional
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
    }

    @Transactional
    public FMResponse checkDataFM(RequestContext context, Long id) {
        return getFmHandlerRegistry().checkData(context, ApplicationConstants.BusinessType.PR.getValue(), id);
    }

    @Transactional
    public FMResponse startRequest(RequestContext context, Long id) {
        FMResponse fmResponse;
        try {
            PrHeader entity = prHeaderRepo
                    .findByCompanyIdAndId(context.getCompanyId(), id)
                    .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));

            Set<Integer> statusAllows = Set.of(
                    ApplicationConstants.STATUS_NEW,
                    ApplicationConstants.STATUS_RE_OPEN
            );
            if (!statusAllows.contains(entity.getStatus())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.not_change_record);
            }

            boolean checkExits = prTransactionRepo.findByCompanyIdAndHeaderId(context.getCompanyId(), id).findAny().isPresent();
            if (!checkExits) {
                throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_transaction);
            }

            // String type = Optional.ofNullable(entity.getType()).orElse(StringUtils.EMPTY);
            // PurType purType = purTypeService.findByCode(context, type);

            String entityName = Pattern
                    .compile("(?=\\p{Upper})")
                    .splitAsStream(PrHeader.class.getSimpleName())
                    .map(String::toLowerCase)
                    .collect(Collectors.joining("_"));

            WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, null);

            log.info("---> PrHeaderService.sendRequest() ---> workflowCode: {}, entityName: {}",
                    workflowConfig.getWorkflowCode(), entityName);

            PrHeader result = workflowService.startRequest(
                    entity, context.getCompanyId(), context.getRequester(), entityName, null,
                    workflowConfig.getWorkflowCode(), entity.getName(), context.getLocale()
            );

            result.setStatus(ApplicationConstants.STATUS_PENDING);
            prHeaderRepo.save(result);
        } catch (Exception e) {
            log.error("---> PrHeaderService.startRequest() ---> Error: {}", e.getMessage());
            throw new BusinessException(e.getMessage());
        } finally {
            fmResponse = getFmHandlerRegistry().createData(context, ApplicationConstants.BusinessType.PR.getValue(), id);
        }

        return fmResponse;
    }

    @Transactional
    public FMResponse cancelRequest(RequestContext context, WorkflowRequest request) {
        FMResponse fmResponse;
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        try {
            PrHeader rootEntity = prHeaderRepo
                    .findByCompanyIdAndId(context.getCompanyId(), rootId)
                    .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

            if (Objects.equals(rootEntity.getStatus(), ApplicationConstants.STATUS_NEW)) {
                rootEntity.setStatus(ApplicationConstants.STATUS_CANCELLED);
                prHeaderRepo.save(rootEntity);
            }

            PrHeader result = workflowService.cancelRequest(rootEntity, context.getCompanyId(), context.getRequester());
            result.setStatus(ApplicationConstants.STATUS_CANCELLED);
            prHeaderRepo.save(result);
        } catch (Exception e) {
            log.error("---> PrHeaderService.cancelRequest() ---> Error: {}", e.getMessage());
            throw new BusinessException(e.getMessage());
        } finally {
            fmResponse = getFmHandlerRegistry().createData(context, ApplicationConstants.BusinessType.PR.getValue(), rootId);
        }
        return fmResponse;
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        String state = Optional.ofNullable(request.getState()).orElse(StringUtils.EMPTY);
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Long processInstanceId = Optional.ofNullable(request.getProcessInstanceId()).orElse(0L);

        if (Objects.equals(rootId, 0L) && Objects.equals(processInstanceId, 0L)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }

        PrHeader rootEntity = prHeaderRepo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), rootId, processInstanceId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        rootEntity.setStatus(status);
        if (ObjectUtils.isEmpty(state)) {
            rootEntity.setState(state);
        }

        prHeaderRepo.save(rootEntity);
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

}
