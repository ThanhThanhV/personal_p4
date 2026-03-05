package com.xdp.po.service.base;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PoHeaderDTO;
import com.xdp.po.dto.ToleranceConfigDTO;
import com.xdp.po.dto.request.RefUsageRequest;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.service.RefUsageService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public abstract class BaseRefUsageService<SRC extends BaseTransactionDTO, TAR extends BaseTransactionDTO> {

    @Autowired
    PoHeaderRepo poHeaderRepo;

    @Autowired
    RefUsageService<SRC, TAR> refUsageService;

    public enum ActionType {
        CHECK,
        SAVE,
        CANCEL
    }

    public Map<Long, List<InfoMessageDTO>> handleRefUsage(
            RequestContext context,
            String transType,
            String targetCode,
            Long targetId,
            ActionType actionType,
            boolean showError
    ) {
        RefUsageRequest<SRC, TAR> request = new RefUsageRequest<>();
        request.setType(transType);
        request.setSourceType(getSourceType());
        request.setTargetType(getTargetType());
        request.setTargetCode(targetCode);

        // Load target
        List<TAR> targetTransactions = loadTargetTransactions(context, targetId);
        request.setTargetTransactions(targetTransactions);

        // Collect refIds
        Set<Long> refIds = targetTransactions.stream()
                .map(BaseTransactionDTO::getRefId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (refIds.isEmpty()) {
            if (isRefRequiredForEmpty()) {
                log.error("---> handleRefUsage() Empty RefIDs NOT ALLOWED for type: {}", getTargetType());
                throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
            } else {
                log.warn("---> handleRefUsage() Empty RefIDs ALLOWED for type: {}", getTargetType());
                return new HashMap<>();
            }
        }

        // Load source
        List<SRC> sourceTransactions = loadSourceTransactions(context, refIds);
        request.setSourceTransactions(sourceTransactions);

        // Load tolerance config
        Map<String, ToleranceConfigDTO> toleranceMap = loadToleranceConfig(context, sourceTransactions);
        request.setToleranceConfigByHeader(toleranceMap);

        // Execute action
        Map<Long, List<InfoMessageDTO>> messages = switch (actionType) {
            case CHECK -> refUsageService.processCheck(context, request);
            case SAVE -> refUsageService.processSave(context, request);
            case CANCEL -> refUsageService.processCancel(context, request);
        };

        if (!showError && ObjectUtils.isNotEmpty(messages)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.data_save_error);
        }

        return messages;
    }

    public Map<Long, List<InfoMessageDTO>> handleRefUsageWithData(
            RequestContext context,
            boolean showError,
            String targetCode,
            List<SRC> sourceTransactions,
            List<TAR> targetTransactions,
            ActionType actionType
    ) {
        RefUsageRequest<SRC, TAR> request = new RefUsageRequest<>();
        request.setShowError(showError);
        request.setSourceType(getSourceType());
        request.setTargetType(getTargetType());
        request.setTargetCode(targetCode);
        request.setSourceTransactions(sourceTransactions);
        request.setTargetTransactions(targetTransactions);

        // Load tolerance config
        Map<String, ToleranceConfigDTO> toleranceMap = loadToleranceConfig(context, sourceTransactions);
        request.setToleranceConfigByHeader(toleranceMap);

        // Execute action
        return switch (actionType) {
            case CHECK -> refUsageService.processCheck(context, request);
            case SAVE -> refUsageService.processSave(context, request);
            case CANCEL -> refUsageService.processCancel(context, request);
        };
    }

    protected Map<String, ToleranceConfigDTO> loadToleranceConfig(
            RequestContext context,
            List<SRC> sourceTransactions
    ) {
        if (ObjectUtils.isEmpty(sourceTransactions)) {
            return Collections.emptyMap();
        }

        Set<String> headerCodes = sourceTransactions.stream()
                .map(BaseTransactionDTO::getHeaderCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (headerCodes.isEmpty()) {
            return Collections.emptyMap();
        }

        String sourceType = getSourceType();
        ApplicationConstants.BusinessType businessType = ApplicationConstants.BusinessType.fromValue(sourceType);

        return switch (businessType) {
            case PR -> Collections.emptyMap(); // No tolerance config for PR
            case PO -> poHeaderRepo.getByCodes(context.getCompanyId(), headerCodes)
                    .collect(Collectors.toMap(
                            PoHeaderDTO::getCode,
                            h -> new ToleranceConfigDTO(
                                    h.getCode(),
                                    h.getToleranceType(),
                                    h.getToleranceRate()
                            )
                    ));
            case GR -> Collections.emptyMap(); // No tolerance config for GR
            default -> {
                log.warn("---> Tolerance config not supported for sourceType: {}", sourceType);
                yield Collections.emptyMap();
            }
        };
    }

    protected boolean isRefRequiredForEmpty() {
        return false;
    }

    protected abstract String getSourceType();

    protected abstract String getTargetType();

    protected abstract List<TAR> loadTargetTransactions(RequestContext context, Long targetId);

    protected abstract List<SRC> loadSourceTransactions(RequestContext context, Set<Long> refIds);

}
