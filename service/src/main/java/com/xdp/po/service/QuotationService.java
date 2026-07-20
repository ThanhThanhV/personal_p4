package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.dto.projection.TaskCountResponse;
import com.xdp.po.dto.request.WorkflowRequest;
import com.xdp.po.dto.search.QuotationSearch;
import com.xdp.po.handler.import_data.ImportHandlerFactory;
import com.xdp.po.handler.import_data.dto.ImportRequest;
import com.xdp.po.handler.import_data.dto.ImportResult;
import com.xdp.po.model.Quotation;
import com.xdp.po.repository.QuotationDetailRepo;
import com.xdp.po.repository.QuotationRepo;
import com.xdp.po.service.base.IBaseHeaderService;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.po.utils.ValidateUtils;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.workflow.sdk.service.WorkflowService;
import io.vertx.core.json.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class QuotationService implements IBaseHeaderService<QuotationDTO, QuotationSearch> {

    final QuotationRepo quotationRepo;
    final QuotationDetailRepo quotationDetailRepo;

    final SupportService supportService;
    final WorkflowService workflowService;

    final ExecuteCrmMdService executeCrmMdService;

    protected QuotationDetailService getQuotationDetailService() {
        return StaticContextAccessor.getBean(QuotationDetailService.class);
    }

    private ImportHandlerFactory<QuotationDTO> getImportHandlerFactory() {
        return StaticContextAccessor.getBean(ImportHandlerFactory.class);
    }

    @Transactional(readOnly = true)
    public Page<QuotationDTO> search(RequestContext context, QuotationSearch search, Pageable pageable) {
        return quotationRepo.search(
                context.getCompanyId(),
                context.getRequester(),
                search.getKeyword(),
                search.getSuppliers(),
                search.getFromExpiredDate(),
                search.getToExpiredDate(),
                search.getStatuses(),
                search.getStatusWork(),
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuotationDTO> getList(RequestContext context, QuotationSearch search) {
        return quotationRepo.getList(
                context.getCompanyId(), search.getKeyword(), search.getSuppliers(),
                search.getFromExpiredDate(), search.getToExpiredDate(),
                search.getStatuses()
        ).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuotationDTO> export(RequestContext context, QuotationSearch search) {
        final Long cid = context.getCompanyId();
        final String uid = context.getRequester();

        List<QuotationDTO> headers;
        Set<Long> quotationIds = search.getIds();

        if (ObjectUtils.isNotEmpty(quotationIds)) {
            headers = quotationRepo.getByIds(cid, quotationIds).toList();
        } else {
            headers = quotationRepo.list(
                    cid, uid,
                    search.getKeyword(),
                    search.getSuppliers(),
                    search.getFromExpiredDate(),
                    search.getToExpiredDate(),
                    search.getStatuses(),
                    search.getStatusWork()
            ).toList();

            quotationIds = headers.stream()
                    .map(QuotationDTO::getId)
                    .collect(Collectors.toSet());
        }

        if (ObjectUtils.isEmpty(quotationIds)) {
            return headers;
        }

        // Lay du lieu va convert
        List<QuotationDetailDTO> details = getQuotationDetailService().findByQuotationIds(context, quotationIds).toList();
        getQuotationDetailService().processBindData(context, details);

        // Lay detail theo quotationId
        Map<Long, List<QuotationDetailDTO>> detailByQuotationId = details
                .stream()
                .collect(Collectors.groupingBy(QuotationDetailDTO::getHeaderId));

        // Gan transaction vao header
        headers.forEach(h -> h.setTransactions(detailByQuotationId.getOrDefault(h.getId(), Collections.emptyList())));
        return headers;
    }

    @Override
    @Transactional(readOnly = true)
    public QuotationDTO getById(RequestContext context, Long id) {
        QuotationDTO dto = quotationRepo.getById(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(QuotationDTO.class, id));
        dto.buildConfigWorkflow();
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public QuotationDTO getByCode(RequestContext context, String code) {
        return quotationRepo.getByCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(QuotationDTO.class, code));
    }

    @Override
    public TaskCountResponse countTask(RequestContext context) {
        return quotationRepo.countTaskSummary(context.getCompanyId(), context.getRequester());
    }

    @Transactional
    public Quotation create(RequestContext context, QuotationDTO dto) {
        validate(dto);
        validateVendor(context, dto);
        dto.setCode(generateCode(context, dto));
        Quotation entity = Quotation.create(context, dto);
        return quotationRepo.save(entity);
    }

    @Transactional
    public Quotation update(RequestContext context, Long id, QuotationDTO dto) {
        Quotation entity = findById(context, id);
        validate(dto, entity);
        validateVendor(context, dto);
        entity.update(context, dto);
        return quotationRepo.save(entity);
    }

    @Transactional
    public Quotation disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public Quotation enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional
    public Quotation changeStatus(RequestContext context, Long id, Integer status) {
        Quotation entity = findById(context, id);
        entity.changeStatus(context, status);
        return quotationRepo.save(entity);
    }

    @Transactional(readOnly = true)
    public Quotation findById(RequestContext context, Long id) {
        return quotationRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(Quotation.class, id));
    }

    @Transactional(readOnly = true)
    public Quotation findByCode(RequestContext context, String code) {
        return quotationRepo.findByCompanyIdAndCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(Quotation.class, code));
    }

    @Transactional(readOnly = true)
    public List<QuotationDTO> getByIds(RequestContext context, Set<Long> ids) {
        try (Stream<QuotationDTO> stream = quotationRepo.getByIds(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    @Transactional
    public ImportResult importData(RequestContext context, ImportRequest<QuotationDTO> request) {
        request.setType(ApplicationConstants.BusinessType.QUOTATION.getValue());
        return getImportHandlerFactory().importData(context, request);
    }

    /*@Transactional
    public Quotation startRequest(RequestContext context, Long id) {
        Integer processStatus = ApplicationConstants.STATUS_PENDING;

        // 1. Lay entity
        Quotation entity = quotationRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(Quotation.class, id));

        // 2.1 Validate
        ValidateUtils.validateStatus(entity.getStatus());

        // 2.2. Validate ton tai transaction khong?
        validateHasTransaction(context, id);

        // 3. Lay ten entityName
        String entityName = StringUtils.toEntityName(Quotation.class);

        // 4. Workflow config
        WorkflowConfig workflowConfig = workflowConfigService.findByEntityAndType(context, entityName, null);

        log.info("---> QuotationService.startRequest() ---> workflowCode: {}, entityName: {}",
                workflowConfig.getWorkflowCode(), entityName);

        // 5. Gui phe duyet
        Quotation result = workflowService.startRequest(
                entity,
                context.getCompanyId(),
                context.getRequester(),
                entityName,
                null,
                workflowConfig.getWorkflowCode(),
                entity.getSupplier(),
                context.getLocale(),
                entity.getId()
        );

        result.setStatus(processStatus);
        quotationRepo.save(result);

        return result;
    }*/

    @Transactional
    public Quotation startRequest(RequestContext context, Long id) {
        Integer processStatus = ApplicationConstants.STATUS_PENDING;

        // 1. Lay entity
        Quotation entity = quotationRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(Quotation.class, id));

        // 2.1 Validate
        ValidateUtils.validateStatus(entity.getStatus());

        // 2.2 Validate ton tai transaction khong?
        validateHasTransaction(context, id);

        // 3. Lay ten entityName
        String entityName = StringUtils.toEntityName(Quotation.class);

        boolean workflowStarted = false;

        // 4. Start Workflow
        try {
            Map<String, Object> variables = MapUtils.processMapperData(
                    JsonObject.mapFrom(entity).getMap()
            );

            workflowService.startRequest(
                    context,
                    entity.getId(),
                    entityName,
                    ApplicationConstants.WorkflowRootType.QUOTATION.name(),
                    entity.getCode() + " - " + entity.getSupplier(),
                    variables
            );

            workflowStarted = true;
        } catch (Exception ex) {
            log.error("---> Start Workflow FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 5. Update status
        try {
            entity.setStatus(processStatus);
            quotationRepo.save(entity);
        } catch (Exception ex) {
            rollbackWorkflow(context, entity, entityName, workflowStarted);

            log.error("---> Update Quotation Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        return entity;
    }

    private void rollbackWorkflow(
            RequestContext context,
            Quotation entity,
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
                    ApplicationConstants.WorkflowRootType.QUOTATION.name()
            );
        } catch (Exception ex) {
            log.error("---> Rollback Workflow FAILED: {}", ex.getMessage(), ex);
        }
    }

    /*@Transactional
    public Quotation cancelRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Integer processStatus = Optional.ofNullable(status).orElse(ApplicationConstants.STATUS_CANCELLED);

        // Validate trang thai
        ValidateUtils.validateStatusCancel(processStatus);

        // 1. Lay entity
        Quotation entity = quotationRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(Quotation.class, rootId));

        Integer prevStatus = entity.getStatus();

        // 2. Neu NEW → update truc tiep khong can qua workflow
        if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
            entity.setStatus(processStatus);
            quotationRepo.save(entity);
            return null;
        }

        // 3. Workflow cancel
        String entityName = StringUtils.toEntityName(Quotation.class);

        workflowService.cancelRequest(
                context,
                entity.getId(),
                entityName,
                ApplicationConstants.WorkflowRootType.QUOTATION.name()
        );

        entity.setStatus(processStatus);
        quotationRepo.save(entity);

        return entity;
    }*/

    @Transactional
    public Quotation cancelRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);
        Integer processStatus = Optional.ofNullable(status).orElse(ApplicationConstants.STATUS_CANCELLED);

        // Validate trang thai
        ValidateUtils.validateStatusCancel(processStatus);

        // 1. Lay entity
        Quotation entity = quotationRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(Quotation.class, rootId));

        Integer prevStatus = entity.getStatus();

        // 2. Neu NEW → update truc tiep khong can qua workflow
        if (Objects.equals(prevStatus, ApplicationConstants.STATUS_NEW)) {
            try {
                entity.setStatus(processStatus);
                quotationRepo.save(entity);
                return null;
            } catch (Exception ex) {
                log.error("---> Cancel Quotation NEW FAILED: {}", ex.getMessage(), ex);
                throw new BusinessException(ex.getMessage());
            }
        }

        String entityName = StringUtils.toEntityName(Quotation.class);

        // 3. Workflow cancel
        try {
            workflowService.cancelRequest(
                    context,
                    entity.getId(),
                    entityName,
                    ApplicationConstants.WorkflowRootType.QUOTATION.name()
            );
        } catch (Exception ex) {
            log.error("---> Workflow Cancel FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        // 4. Update status
        try {
            entity.setStatus(processStatus);
            quotationRepo.save(entity);
        } catch (Exception ex) {
            log.error("---> Update Quotation Cancel Status FAILED: {}", ex.getMessage(), ex);
            throw new BusinessException(ex.getMessage());
        }

        return entity;
    }

    @Transactional
    public void finishRequest(RequestContext context, Integer status, WorkflowRequest request) {
        Long rootId = Optional.ofNullable(request.getRootId()).orElse(0L);

        ValidateUtils.validateInput(rootId);

        // 1. Lay entity
        Quotation entity = quotationRepo
                .findByCompanyIdAndId(context.getCompanyId(), rootId)
                .orElseThrow(() -> new EntityNotFoundException(Quotation.class, rootId));

        // 2. Update status & state
        entity.setStatus(status);
        quotationRepo.save(entity);
    }

    private void validate(QuotationDTO dto) {
        validateRequired(dto);
    }

    private void validate(QuotationDTO dto, Quotation entity) {
        validateRequired(dto);

        if (ObjectUtils.isNotEmpty(entity)) {
            if (!Objects.equals(dto.getCode(), entity.getCode())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.quotation_not_change_code);
            }
        }
    }

    private void validateRequired(QuotationDTO dto) {
        if (ObjectUtils.isEmpty(dto.getSupplier())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.quotation_not_blank_supplier);
        }
        if (ObjectUtils.isEmpty(dto.getCurrency())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.quotation_not_blank_currency);
        }
        if (ObjectUtils.isEmpty(dto.getExchangeRate())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.quotation_not_blank_exchange_rate);
        }
    }

    private void validateVendor(RequestContext context, QuotationDTO dto) {
        Map<String, VendorDTO> vendorDTOMap = executeCrmMdService.getVendorByMap(context, Set.of(dto.getSupplier()));
        if (ObjectUtils.isEmpty(vendorDTOMap.get(dto.getSupplier()))) {
            throw new BusinessException(ApplicationConstants.ValidationCode.quotation_not_found_supplier);
        }
    }

    public String generateCode(RequestContext context, QuotationDTO dto) {
        return supportService.generateCode(context, ApplicationConstants.EntityType.quotation);
    }

    private void validateHasTransaction(RequestContext context, Long quotationId) {
        boolean exists = quotationDetailRepo.existsAllByCompanyIdAndQuotationId(context.getCompanyId(), quotationId);

        if (!exists) {
            throw new BusinessException(ApplicationConstants.ValidationCode.quotation_not_blank_detail);
        }
    }

}
