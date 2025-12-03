package com.xdp.po.service.base;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.request.RefUsageRequest;
import com.xdp.po.service.RefUsageService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
public abstract class BaseRefUsageService<SRC extends BaseTransactionDTO, TAR extends BaseTransactionDTO> {

    @Autowired
    RefUsageService<SRC, TAR> refUsageService;

    public enum ActionType {
        CHECK,
        SAVE,
        CANCEL
    }

    @Transactional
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

        // Execute action
        return switch (actionType) {
            case CHECK -> refUsageService.processCheck(context, request);
            case SAVE -> refUsageService.processSave(context, request);
            case CANCEL -> refUsageService.processCancel(context, request);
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
