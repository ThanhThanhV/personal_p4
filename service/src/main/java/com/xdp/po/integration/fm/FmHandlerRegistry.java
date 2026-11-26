package com.xdp.po.integration.fm;

import com.xdp.fm.sdk.api.SharedFmSupportAPI;
import com.xdp.fm.sdk.api.SharedIntegrationConfigAPI;
import com.xdp.fm.sdk.dto.IntegrationConfigDTO;
import com.xdp.fm.sdk.payload.response.BudgetTransactionResponse;
import com.xdp.fm.sdk.payload.response.CarryoverOrCloseResponse;
import com.xdp.fm.sdk.payload.response.IntegratedTransactionResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FmHandlerRegistry {

    @Value("${spring.application.name:scm-po-service}")
    String application;

    @Autowired
    SharedFmSupportAPI fmSupportAPI;

    @Autowired
    FmClosureConfigClient closureConfig;

    @Autowired
    SharedIntegrationConfigAPI sharedIntegrationConfigAPI;

    final Map<String, FmHandler<?, ?>> handlerMap = new HashMap<>();

    @Autowired
    public FmHandlerRegistry(List<FmHandler<?, ?>> handlers) {
        for (FmHandler<?, ?> h : handlers) {
            String key = h.getType().toUpperCase(Locale.ROOT);
            if (handlerMap.containsKey(key)) {
                throw new IllegalStateException("---> Duplicate FM handler registered for type: " + key);
            }
            handlerMap.put(key, h);
            log.info("---> Registered FM handler: {} -> {}", key, h.getClass().getSimpleName());
        }
    }

    @SuppressWarnings("unchecked")
    public <T, Z> FmHandler<T, Z> getHandler(String type) {
        if (ObjectUtils.isEmpty(type)) {
            throw new IllegalArgumentException("Type cannot be null");
        }
        FmHandler<?, ?> handler = handlerMap.get(type.toUpperCase(Locale.ROOT));
        if (handler == null) {
            throw new IllegalArgumentException("---> No FM adapter found for type: " + type);
        }
        return (FmHandler<T, Z>) handler;
    }

    public FMResponse checkData(RequestContext context, String type, Long headerId) {
        return execWithFMCheck(context, () -> getHandler(type).checkData(context, headerId));
    }

    public FMResponse createData(RequestContext context, String type, Long headerId, Integer status) {
        return execWithFMCheck(context, () -> getHandler(type).createData(context, headerId, status));
    }

    public FMResponse cancelData(RequestContext context, String type, Long headerId) {
        return execWithFMCheck(context, () -> getHandler(type).cancelData(context, headerId));
    }

    public void deleteData(RequestContext context, String type, Long headerId) {
        if (isBlockedByFM(context)) {
            return;
        }
        getHandler(type).deleteData(context, headerId);
    }

    /**
     * Migration không được coi lỗi đọc cấu hình FM là đã xóa thành công.
     */
    public void deleteForMigration(RequestContext context, String type, Long headerId) {
        if (fmSupportAPI.checkConfigFM(context, application)) {
            getHandler(type).deleteData(context, headerId);
        }
    }

    public FMResponse closeData(RequestContext context, String type, String headerCode) {
        return execWithFMCheck(context, () -> getHandler(type).closeData(context, headerCode));
    }

    /** Đóng chứng từ cần xác nhận cấu hình và đọc lại FM; timeout không đồng nghĩa tắt ngân sách. */
    public void closeDataStrict(RequestContext context, String type, String code) {
        if (!closureConfig.isEnabled(context, application)) return;
        FmHandler<?, ?> handler = getHandler(type);
        if (!handler.checkClose(context, code)) handler.closeData(context, code);
        if (!handler.checkClose(context, code)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.gr_inventory_fm_not_closed);
        }
    }

    public FMResponse changeStatusData(RequestContext context, String type, Long headerId, Integer status) {
        return execWithFMCheck(context, () -> getHandler(type).changeStatusData(context, headerId, status));
    }

    public Map<String, Object> getConfigMappingData(RequestContext context, IntegrationConfigDTO dto) {
        if (isBlockedByFM(context)) {
            return Map.of();
        }
        Map<String, Object> result = sharedIntegrationConfigAPI.getConfigMappingData(context, dto);
        return ObjectUtils.isNotEmpty(result) ? result : Map.of();
    }

    private <T> FMResponse execWithFMCheck(RequestContext context, Supplier<T> supplier) {
        FMResponse fmResponse = FMResponse.builder()
                .checkFM(true)
                .build();

        if (isBlockedByFM(context)) {
            fmResponse.setCheckFM(false);
            return fmResponse;
        }

        T result = supplier.get();

        if (result instanceof BudgetTransactionResponse budgetResponse) {
            fmResponse.setBudgetTransactionResponse(budgetResponse);
        } else if (result instanceof IntegratedTransactionResponse integratedResponse) {
            fmResponse.setIntegratedTransactionResponse(integratedResponse);
        } else if (result instanceof CarryoverOrCloseResponse closeResponse) {
            fmResponse.setCarryoverOrCloseResponse(closeResponse);
        }

        return fmResponse;
    }

    private boolean isBlockedByFM(RequestContext context) {
        try {
            boolean allowed = fmSupportAPI.checkConfigFM(context, application);
            if (!allowed) {
                log.warn("---> FM check blocked for application {} -> skip execution", application);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("---> FM check failed for application {} -> treat as blocked, cause={}", application,
                    e.getMessage(), e);
            return true;
        }
    }

}
