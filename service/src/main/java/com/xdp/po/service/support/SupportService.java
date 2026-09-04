package com.xdp.po.service.support;

import com.xdp.fm.sdk.dto.IntegrationConfigDTO;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.md.sdk.MdServiceShare;
import com.xdp.po.dto.request.SupportProcessRequest;
import com.xdp.po.integration.MasterDataService;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PrHeader;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.Application;
import com.xdp.po.utils.ApplicationConstants.BusinessIntegrationField;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import com.xdp.workflow.sdk.service.WorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class SupportService {

    private static final Set<String> SUPPORT_KEYS = Set.of("hieuboy", "vip.hieuboy", "zimji");

    @Value("${nspace.service.application:scm-po-service}")
    public String application;

    final MdServiceShare mdServiceShare;
    final MasterDataService masterDataService;
    final WorkflowService workflowService;

    protected FmHandlerRegistry getFmHandlerRegistry() {
        return StaticContextAccessor.getBean(FmHandlerRegistry.class);
    }

    public Map<String, Object> getItemGroupWithCI(RequestContext context) {
        IntegrationConfigDTO dto = IntegrationConfigDTO.builder()
                .application(this.application)
                .sourceModule(Application.MD_SERVICE.getValue())
                .sourceBusinessObject(BusinessIntegrationField.ITEM_GROUP_SCM.getValue())
                .targetModule(Application.FM_SERVICE.getValue())
                .targetBusinessObject(BusinessIntegrationField.COMMITMENT_ITEM.getValue())
                .build();
        return getFmHandlerRegistry().getConfigMappingData(context, dto);
    }

    public void cancelWorkflow(RequestContext context, SupportProcessRequest request) {
        ApplicationConstants.WorkflowRootType workflowType = validateSupportRequest(request);

        String entityName = switch (workflowType) {
            case PR -> StringUtils.toEntityName(PrHeader.class);
            case PO -> StringUtils.toEntityName(PoHeader.class);
            case GR -> StringUtils.toEntityName(GrHeader.class);
            default -> throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        };

        workflowService.cancelRequest(
                context,
                request.getId(),
                entityName,
                workflowType.name()
        );
        log.info(
                "---> SupportService.cancelWorkflow() ---> Cancelled workflow [companyId={}, requester={}, type={}, id={}]",
                context.getCompanyId(), context.getRequester(), workflowType, request.getId()
        );
    }

    public ApplicationConstants.WorkflowRootType validateSupportRequest(SupportProcessRequest request) {
        if (request == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }
        return validateSupportRequest(request.getType(), request.getId(), request.getKey());
    }

    public ApplicationConstants.WorkflowRootType validateSupportRequest(String type, Long id, String key) {
        if (id == null || id <= 0 || StringUtils.isBlank(type) || StringUtils.isBlank(key)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }
        if (!SUPPORT_KEYS.contains(key.trim())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }

        try {
            ApplicationConstants.WorkflowRootType workflowType = ApplicationConstants.WorkflowRootType.valueOf(
                    type.trim().toUpperCase(Locale.ROOT)
            );
            if (Set.of(
                    ApplicationConstants.WorkflowRootType.PR,
                    ApplicationConstants.WorkflowRootType.PO,
                    ApplicationConstants.WorkflowRootType.GR
            ).contains(workflowType)) {
                return workflowType;
            }
        } catch (IllegalArgumentException ignored) {
            // Handled by the common invalid-request response below.
        }
        throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
    }

    public void checkIsOpenPeriod(RequestContext context, ApplicationConstants.MODULE_ID moduleId, Instant checkDate) {
        masterDataService.checkPeriodIsOpen(context, ApplicationConstants.MODULE_ID.ALL.name(), checkDate, true);
        masterDataService.checkPeriodIsOpen(context, moduleId.name(), checkDate, true);
    }

    public String generateCode(RequestContext context, ApplicationConstants.EntityType entityType) {
        return generateCode(context, entityType, null);
    }

    public String generateCode(
            RequestContext context,
            ApplicationConstants.EntityType entityType,
            Map<String, Object> dataReplace
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("application", this.application);
        payload.put("refType", "autoCode");
        payload.put("refId", entityType.getValue());

        if (MapUtils.isNotEmpty(dataReplace)) {
            payload.put("dataReplace", dataReplace);
            if (dataReplace.containsKey("date")) {
                payload.put("date", dataReplace.get("date"));
            }
        }

        try {
            String code = mdServiceShare.genCodeByRef(context.getCompanyId(), context.getRequester(), payload, true);
            if (StringUtils.isBlank(code)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.not_found_config_generate_code);
            }
            return code;
        } catch (Exception e) {
            log.error("---> SupportService.generateCode() ---> Error generating code for entityType [{}]: {}", entityType, e.getMessage(), e);
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.data_error_when_call_service,
                    "[MD-Service]",
                    e.getMessage()
            );
        }
    }

    public Map<Integer, String> generateCodeByMap(
            RequestContext context,
            ApplicationConstants.EntityType entityType,
            Integer count
    ) {
        return generateCodeByMap(context, entityType, Collections.emptyMap(), count);
    }

    public Map<Integer, String> generateCodeByMap(
            RequestContext context,
            ApplicationConstants.EntityType entityType,
            Map<String, Object> dataReplace,
            Integer count
    ) {
        List<String> codes = generateCodes(context, entityType, dataReplace, count);

        if (codes.size() != count) {
            log.warn("---> Generated codes size [{}] not equal requested count [{}]", codes.size(), count);
        }

        return mapIndexByCode(codes);
    }

    public List<String> generateCodes(
            RequestContext context,
            ApplicationConstants.EntityType entityType,
            Map<String, Object> dataReplace,
            Integer count
    ) {
        validateCount(count);

        try {
            Map<String, Object> extraParams = new HashMap<>();
            if (MapUtils.isNotEmpty(dataReplace)) {
                    extraParams.put("date", dataReplace.get("date"));
            }

            List<String> codes = mdServiceShare.genCodesByRef(
                    context.getCompanyId(), context.getRequester(),
                    this.application, "autoCode", entityType.getValue(), count,
                    extraParams, dataReplace, true
            );
            if (ObjectUtils.isEmpty(codes)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.not_found_config_generate_code);
            }
            return codes;
        } catch (Exception e) {
            log.error("---> SupportService.generateCodes() ---> Error generating code for entityType [{}]: {}", entityType, e.getMessage(), e);
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.data_error_when_call_service,
                    "[MD-Service]",
                    e.getMessage()
            );
        }
    }

    private void validateCount(Integer count) {
        if (count == null || count <= 0) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }
    }

    public Map<Integer, String> mapIndexByCode(List<String> codes) {
        return IntStream.range(0, codes.size())
                .boxed()
                .collect(Collectors.toMap(
                        i -> i + 1,
                        codes::get,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

}
