package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.GrnHeaderSearch;
import com.xdp.po.model.GrnHeader;
import com.xdp.po.model.WorkflowConfig;
import com.xdp.po.repository.GrnHeaderRepo;
import com.xdp.po.repository.GrnTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.scm_po.sdk.dto.GrnHeaderDTO;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrnHeaderService {

    final GrnHeaderRepo repo;
    final GrnTransactionRepo grnTransactionRepo;

    final SupportService supportService;
    final WorkflowConfigService workflowConfigService;
    final WorkflowService<GrnHeader> workflowService;

    @Transactional(readOnly = true)
    public Page<GrnHeaderDTO> search(RequestContext context, GrnHeaderSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getTransCode(),
                search.getFromDate(),
                search.getToDate(),
                search.getFromDocumentDate(),
                search.getToDocumentDate(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<GrnHeaderDTO> searchForRef(RequestContext context, String keyword, Pageable pageable) {
        keyword = Optional.ofNullable(keyword).orElse("#");
        return repo.searchForRef(
                context.getCompanyId(),
                keyword,
                pageable
        );
    }

    @Transactional
    public GrnHeader create(RequestContext context, GrnHeaderDTO dto) {
        validate(dto);
        dto.setCode(generateCode(context, dto));
        GrnHeader entity = GrnHeader.of(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public GrnHeader update(RequestContext context, Long id, GrnHeaderDTO dto) {
        GrnHeader entity = getById(context, id);
        validate(dto, entity);
        entity.update(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public GrnHeader changeStatus(RequestContext context, Long id, Integer status) {
        GrnHeader entity = getById(context, id);
        entity.changeStatus(context, status);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public GrnHeader getById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrnHeader.class, id));
    }

    @Transactional(readOnly = true)
    public GrnHeaderDTO getByCode(RequestContext context, String code) {
        return repo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(GrnHeader.class, code));
    }

    @Transactional(readOnly = true)
    public Stream<GrnHeader> getByIds(RequestContext context, Set<Long> ids) {
        return repo.findByCompanyIdAndIdIn(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public List<GrnHeaderDTO> getByCodes(RequestContext context, Set<String> codes) {
        try (Stream<GrnHeaderDTO> stream = repo.getByCodes(context.getCompanyId(), codes)) {
            return stream.toList();
        }
    }

    @Transactional
    public GrnHeader startRequest(RequestContext context, Long id) {
        GrnHeader entity = repo
                .findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrnHeader.class, id));

        Set<Integer> statusAllows = Set.of(
                STATUS_NEW,
                STATUS_RE_OPEN
        );
        if (!statusAllows.contains(entity.getStatus())) {
            throw new BusinessException(ValidationCode.not_change_record);
        }

        String entityName = Pattern
                .compile("(?=\\p{Upper})")
                .splitAsStream(GrnHeader.class.getSimpleName())
                .map(String::toLowerCase)
                .collect(Collectors.joining("_"));

        WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, null);

        log.info("---> GrnHeaderService.sendRequest() ---> workflowCode: {}, entityName: {}",
                workflowConfig.getWorkflowCode(), entityName);

        GrnHeader result = workflowService.startRequest(
                entity, context.getCompanyId(), context.getRequester(), entityName, null,
                workflowConfig.getWorkflowCode(), entity.getCode(), context.getLocale()
        );

        result.setStatus(STATUS_PENDING);
        repo.save(result);

        return result;
    }

    @Transactional
    public GrnHeader cancelRequest(RequestContext context, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        GrnHeader rootEntity = repo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(GrnHeader.class, rootId));

        if (Objects.equals(rootEntity.getStatus(), STATUS_NEW)) {
            rootEntity.setStatus(STATUS_CANCELLED);
            repo.save(rootEntity);
            return rootEntity;
        }

        GrnHeader result = workflowService.cancelRequest(rootEntity, context.getCompanyId(), context.getRequester());
        result.setStatus(STATUS_CANCELLED);
        repo.save(result);

        return result;
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        String state = Optional.ofNullable(request.getState()).orElse(StringUtils.EMPTY);
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Long processInstanceId = Optional.ofNullable(request.getProcessInstanceId()).orElse(0L);

        if (Objects.equals(rootId, 0L) && Objects.equals(processInstanceId, 0L)) {
            throw new BusinessException(ValidationCode.request_invalid);
        }

        GrnHeader rootEntity = repo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), rootId, processInstanceId)
                .orElseThrow(() -> new EntityNotFoundException(GrnHeader.class, rootId));

        rootEntity.setStatus(status);
        if (ObjectUtils.isEmpty(state)) {
            rootEntity.setState(state);
        }

        repo.save(rootEntity);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getByProcessInstanceId(RequestContext context, Long processId) {
        GrnHeader entity = repo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), 0L, processId)
                .orElseThrow(() -> new EntityNotFoundException(GrnHeader.class, processId));

        Map<String, Object> result = new HashMap<>();
        result.put("id", entity.getId());

        return result;
    }

    private void validate(GrnHeaderDTO dto) {
        validateRequired(dto.getType(), dto.getTransCode(), dto.getCurrency(), dto.getExchangeRate());
    }

    private void validate(GrnHeaderDTO dto, GrnHeader entity) {
        validateRequired(dto.getType(), dto.getTransCode(), dto.getCurrency(), dto.getExchangeRate());

        if (ObjectUtils.isNotEmpty(entity)) {
            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ValidationCode.grn_header_not_change_code);
            }
        }
    }

    private void validateRequired(Object type, Object transCode, Object currency, Object exchangeRate) {
        if (ObjectUtils.isEmpty(type)) {
            throw new BusinessException(ValidationCode.grn_header_not_blank_type);
        }
        if (ObjectUtils.isEmpty(transCode)) {
            throw new BusinessException(ValidationCode.grn_header_not_blank_trans_code);
        }
        if (ObjectUtils.isEmpty(currency)) {
            throw new BusinessException(ValidationCode.grn_header_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(exchangeRate)) {
            throw new BusinessException(ValidationCode.grn_header_not_blank_exchange_rate);
        }
    }

    public String generateCode(RequestContext context, GrnHeaderDTO dto) {
        return supportService.generateCode(context, EntityType.grn_header, Map.of(GenCodeType.TRANSCODE.getValue(), dto.getTransCode()));
    }

}
