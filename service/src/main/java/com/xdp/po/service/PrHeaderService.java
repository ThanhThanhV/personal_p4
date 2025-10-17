package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.PrHeaderSearch;
import com.xdp.po.dto.search.PrTransactionSearch;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PurType;
import com.xdp.po.model.WorkflowConfig;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PrHeaderDTO;
import com.xdp.scm_po.sdk.dto.PrTransactionDTO;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrHeaderService {

    final PrHeaderRepo repo;
    final PrTransactionRepo prTransactionRepo;

    final PurTypeService purTypeService;
    final SupportService supportService;
    final WorkflowConfigService workflowConfigService;
    final WorkflowService<PrHeader> workflowService;

    @Transactional
    public PrHeader create(RequestContext context, PrHeaderDTO dto) {
        validate(dto);
        dto.setCode(generateCode(context, dto));
        PrHeader entity = PrHeader.of(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public PrHeader update(RequestContext context, Long id, PrHeaderDTO dto) {
        PrHeader entity = findById(context, id);
        validate(dto, entity);
        entity.updateFrom(context, dto);
        return repo.save(entity);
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
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public PrHeader findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));
    }

    @Transactional(readOnly = true)
    public Optional<PrHeader> findByCode(RequestContext context, String code) {
        return repo.findByCompanyIdAndCode(context.getCompanyId(), code);
    }

    @Transactional(readOnly = true)
    public Stream<com.xdp.scm_po.sdk.dto.PrHeaderDTO> getByIds(RequestContext context, Set<Long> ids) {
        return repo.getByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public Page<PrHeader> search(RequestContext context, PrHeaderSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getType(),
                search.getCode(),
                search.getName(),
                search.getFromRequestDate(),
                search.getToRequestDate(),
                search.getFromPromiseDate(),
                search.getToPromiseDate(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<com.xdp.scm_po.sdk.dto.PrHeaderDTO> searchBy(RequestContext context, PrTransactionSearch search, Pageable pageable) {
        Integer status = ObjectUtils.isEmpty(search.getStatus()) || search.getStatus() == -1
                ? ApplicationConstants.STATUS_APPROVED
                : search.getStatus();

        Page<PrTransactionDTO> page = prTransactionRepo.searchBy(
                context.getCompanyId(),
                search.getKeyword(),
                search.getType(),
                search.getItemId(),
                search.getFromRequestDate(),
                search.getToRequestDate(),
                search.getFromPromiseDate(),
                search.getToPromiseDate(),
                status,
                pageable
        );

        if (page.isEmpty()) {
            return Page.empty(pageable);
        }

        // Group item theo prHeaderId
        Map<Long, List<PrTransactionDTO>> transactionsByPrHeaderId = page.getContent().stream()
                .collect(Collectors.groupingBy(PrTransactionDTO::getPrHeaderId));

        // Lay header va build map
        Map<Long, com.xdp.scm_po.sdk.dto.PrHeaderDTO> headerMap = getByIds(context, transactionsByPrHeaderId.keySet())
                .collect(Collectors.toMap(com.xdp.scm_po.sdk.dto.PrHeaderDTO::getId, Function.identity()));

        // Ghep header + items, giu nguyen thu theo goc
        List<com.xdp.scm_po.sdk.dto.PrHeaderDTO> results = transactionsByPrHeaderId.keySet().stream()
                .map(prHeaderId -> {
                    com.xdp.scm_po.sdk.dto.PrHeaderDTO header = headerMap.get(prHeaderId);
                    if (ObjectUtils.isNotEmpty(header)) {
                        header.setPrTransactionDTOs(transactionsByPrHeaderId.getOrDefault(prHeaderId, List.of()));
                    }
                    return header;
                })
                .filter(Objects::nonNull)
                .toList();

        return new PageImpl<>(results, pageable, page.getTotalElements());
    }

    @Transactional
    public PrHeader startRequest(RequestContext context, Long id) {
        PrHeader entity = repo
                .findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, id));

        Set<Integer> statusAllows = Set.of(
                ApplicationConstants.STATUS_NEW,
                ApplicationConstants.STATUS_RE_OPEN
        );
        if (!statusAllows.contains(entity.getStatus())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_change_record);
        }

        String type = Optional.ofNullable(entity.getType()).orElse(StringUtils.EMPTY);
        PurType purType = purTypeService.findByCode(context, type);

        String entityName = Pattern
                .compile("(?=\\p{Upper})")
                .splitAsStream(PrHeader.class.getSimpleName())
                .map(String::toLowerCase)
                .collect(Collectors.joining("_"));

        WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, purType.getTransType());

        log.info("---> PrHeaderService.sendRequest() ---> workflowCode: {}, entityName: {}",
                workflowConfig.getWorkflowCode(), entityName);

        PrHeader result = workflowService.startRequest(
                entity, context.getCompanyId(), context.getRequester(), entityName, null,
                workflowConfig.getWorkflowCode(), entity.getName(), context.getLocale()
        );

        result.setStatus(ApplicationConstants.STATUS_PENDING);
        repo.save(result);

        return result;
    }

    @Transactional
    public PrHeader cancelRequest(RequestContext context, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        PrHeader rootEntity = repo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        if (Objects.equals(rootEntity.getStatus(), ApplicationConstants.STATUS_NEW)) {
            rootEntity.setStatus(ApplicationConstants.STATUS_CANCELLED);
            repo.save(rootEntity);
            return rootEntity;
        }

        PrHeader result = workflowService.cancelRequest(rootEntity, context.getCompanyId(), context.getRequester());
        result.setStatus(ApplicationConstants.STATUS_CANCELLED);
        repo.save(result);

        return result;
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        String state = Optional.ofNullable(request.getState()).orElse(StringUtils.EMPTY);
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Long processInstanceId = Optional.ofNullable(request.getProcessInstanceId()).orElse(0L);

        if (Objects.equals(rootId, 0L) && Objects.equals(processInstanceId, 0L)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }

        PrHeader rootEntity = repo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), rootId, processInstanceId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, rootId));

        rootEntity.setStatus(status);
        if (ObjectUtils.isEmpty(state)) {
            rootEntity.setState(state);
        }

        repo.save(rootEntity);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getByProcessInstanceId(RequestContext context, Long processId) {
        PrHeader entity = repo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), 0L, processId)
                .orElseThrow(() -> new EntityNotFoundException(PrHeader.class, processId));

        Map<String, Object> result = new HashMap<>();
        result.put("id", entity.getId());

        return result;
    }

    private void validate(PrHeaderDTO dto) {
        validateRequired(dto.getType(), dto.getCurrency(), dto.getExchangeRate());
    }

    private void validate(PrHeaderDTO dto, PrHeader entity) {
        validateRequired(dto.getType(), dto.getCurrency(), dto.getExchangeRate());

        if (ObjectUtils.isNotEmpty(entity)) {
            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_change_code);
            }
        }
    }

    private void validateRequired(Object type, Object currency, Object exchangeRate) {
        if (ObjectUtils.isEmpty(type)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_type);
        }
        if (ObjectUtils.isEmpty(currency)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(exchangeRate)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pr_header_not_blank_exchange_rate);
        }
    }

    public String generateCode(RequestContext context, PrHeaderDTO dto) {
        return supportService.generateCode(context, ApplicationConstants.EntityType.pr_header);
    }

}
