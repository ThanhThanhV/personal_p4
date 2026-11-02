package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.utils.ApplicationConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
@Slf4j
@RequiredArgsConstructor
public class NoticeFailureLogService {

    private final LogSyncDataService logSyncDataService;

    public void logFailure(RequestContext context, String code, String type, String method, Exception error) {
        log.error("Notice failed: companyId={}, code={}, type={}, method={}",
                context.getCompanyId(), code, type, method, error);
        try {
            LogSyncData entry = LogSyncData.of(context, code, method, type,
                    ApplicationConstants.LogSyncDataStatus.ERROR.name());
            Instant end = Instant.now();
            entry.setStatus(ApplicationConstants.ENTITY_INACTIVE);
            entry.setMessageError(error.toString());
            entry.setStackTrace(ExceptionUtils.getStackTrace(error));
            entry.setEndDate(end);
            entry.setModifiedDate(end);
            entry.setTimeSync(Duration.between(entry.getStartDate(), end).toMillis() / 1000.0);
            // Goi qua bean khac de REQUIRES_NEW cua saveLog co hieu luc.
            logSyncDataService.saveLog(entry);
        } catch (Exception logError) {
            // Loi ghi log cung khong duoc anh huong den ket qua phe duyet/gui thong bao.
            log.error("Cannot save notice failure to log_sync_data: companyId={}, code={}, method={}",
                    context.getCompanyId(), code, method, logError);
        }
    }
}
