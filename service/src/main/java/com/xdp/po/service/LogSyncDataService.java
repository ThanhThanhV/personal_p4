package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.LogSyncDataRecord;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.repository.LogSyncDataRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.LogSyncDataStatus;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class LogSyncDataService {

    private final LogSyncDataRepo logSyncDataRepo;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveLog(LogSyncData log) {
        logSyncDataRepo.save(log);
    }

    public <H> LogSyncDataRecord<H> logProcess(
            RequestContext context,
            String code,
            String method,
            String type,
            Supplier<H> supplier,
            boolean throwOnError
    ) {
        Instant start = Instant.now();

        LogSyncData logSyncData = LogSyncData.of(
                context,
                code,
                method,
                type,
                LogSyncDataStatus.INIT.name()
        );

        H result;
        boolean success = false;

        try {
            result = supplier.get();

            success = true;

            if (result != null) {
                logSyncData.setMessageError(toJson(result));
            }

            return new LogSyncDataRecord<>(result, logSyncData);

        } catch (Exception e) {
            logSyncData.setStatus(ApplicationConstants.ENTITY_INACTIVE);
            logSyncData.setState(LogSyncDataStatus.ERROR.name());
            logSyncData.setMessageError(e.getMessage());
            logSyncData.setStackTrace(ExceptionUtils.getStackTrace(e));

            if (throwOnError) {
                throw e;
            }

            return new LogSyncDataRecord<>(null, logSyncData);
        } finally {
            Instant end = Instant.now();

            logSyncData.setEndDate(end);
            logSyncData.setTimeSync(Duration.between(start, end).toMillis() / 1000.0);
            logSyncData.setModifiedDate(end);
            logSyncData.setUpdateBy(
                    ObjectUtils.isEmpty(context.getRequester())
                            ? "system"
                            : context.getRequester()
            );

            if (success) {
                logSyncData.setState(LogSyncDataStatus.SUCCESS.name());
                logSyncData.setStatus(ApplicationConstants.ENTITY_ACTIVE);
            }

            saveLog(logSyncData);
        }
    }

    public LogSyncDataRecord<Void> logProcessVoid(
            RequestContext context,
            String code,
            String method,
            String type,
            Runnable runnable,
            boolean throwOnError
    ) {

        return logProcess(context, code, method, type,
                () -> {
                    runnable.run();
                    return null;
                },
                throwOnError
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "---> Serialize error: " + e.getMessage();
        }
    }

}