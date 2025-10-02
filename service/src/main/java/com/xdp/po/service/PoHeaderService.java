package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.mapper.PoHeaderMapper;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.WorkflowConfig;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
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

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PoHeaderService {

    final PoHeaderRepo repo;
    final WorkflowConfigService workflowConfigService;

    final WorkflowService<PoHeader> workflowService;

    @Transactional(readOnly = true)
    public Page<PoHeader> search(RequestContext context, BasicSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getKeyword(),
                search.getType(),
                search.getCode(),
                search.getName(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<PoHeader> searchForRef(RequestContext context, String keyword, Pageable pageable) {
        keyword = Optional.ofNullable(keyword).orElse("#");
        return repo.searchForRef(
                context.getCompanyId(),
                keyword,
                pageable
        );
    }

    @Transactional
    public PoHeader create(RequestContext context, PoHeaderDTO dto) {
        PoHeader entity = PoHeaderMapper.create(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public PoHeader update(RequestContext context, Long id, PoHeaderDTO dto) {
        PoHeader entity = getById(context, id);
        PoHeaderMapper.update(context, entity, dto);
        return repo.save(entity);
    }

    @Transactional
    public PoHeader changeStatus(RequestContext context, Long id, Integer status) {
        PoHeader entity = getById(context, id);
        PoHeaderMapper.changeStatus(context, entity, status);
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public PoHeader getById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));
    }

    @Transactional(readOnly = true)
    public Optional<PoHeader> getByCode(RequestContext context, String code) {
        return repo.findByCompanyIdAndCode(context.getCompanyId(), code);
    }

    @Transactional(readOnly = true)
    public Stream<PoHeader> getByIds(RequestContext context, Set<Long> ids) {
        return repo.findByCompanyIdAndIdIn(context.getCompanyId(), ids);
    }

    @Transactional
    public PoHeader startRequest(RequestContext context, Long id) {
        PoHeader entity = repo
                .findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, id));

        Set<Integer> statusAllows = Set.of(
                ApplicationConstants.STATUS_NEW,
                ApplicationConstants.STATUS_RE_OPEN
        );
        if (!statusAllows.contains(entity.getStatus())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.not_change_record);
        }

        String entityName = Pattern
                .compile("(?=\\p{Upper})")
                .splitAsStream(PoHeader.class.getSimpleName())
                .map(String::toLowerCase)
                .collect(Collectors.joining("_"));

        WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, null);

        log.info("---> PoHeaderService.sendRequest() ---> workflowCode: {}, entityName: {}",
                workflowConfig.getWorkflowCode(), entityName);

        PoHeader result = workflowService.startRequest(
                entity, context.getCompanyId(), context.getRequester(), entityName, null,
                workflowConfig.getWorkflowCode(), entity.getName(), context.getLocale()
        );

        result.setStatus(ApplicationConstants.STATUS_PENDING);
        repo.save(result);

        return result;
    }

    @Transactional
    public PoHeader cancelRequest(RequestContext context, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        PoHeader rootEntity = repo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        if (Objects.equals(rootEntity.getStatus(), ApplicationConstants.STATUS_NEW)) {
            rootEntity.setStatus(ApplicationConstants.STATUS_CANCELLED);
            repo.save(rootEntity);
            return rootEntity;
        }

        PoHeader result = workflowService.cancelRequest(rootEntity, context.getCompanyId(), context.getRequester());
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

        PoHeader rootEntity = repo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), rootId, processInstanceId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, rootId));

        rootEntity.setStatus(status);
        if (ObjectUtils.isEmpty(state)) {
            rootEntity.setState(state);
        }

        repo.save(rootEntity);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getByProcessInstanceId(RequestContext context, Long processId) {
        PoHeader entity = repo
                .findByCompanyIdAndIdOrProcessInstanceId(context.getCompanyId(), 0L, processId)
                .orElseThrow(() -> new EntityNotFoundException(PoHeader.class, processId));

        Map<String, Object> result = new HashMap<>();
        result.put("id", entity.getId());

        return result;
    }

}
