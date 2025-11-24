package com.xdp.po.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.fm.sdk.utils.AppConstants;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.repository.LogSyncDataRepo;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class LogSyncDataService {

    private final LogSyncDataRepo logSyncDataRepo;
    private final ObjectMapper objectMapper;

    public <T> LogSyncData logProcess(RequestContext context,
                                      String headerCode, String method, String type,
                                      Supplier<T> supplier) {
        Date start = new Date();
        LogSyncData log = LogSyncData.builder()
                .companyId(context.getCompanyId())
                .headerCode(headerCode)
                .method(method)
                .type(type)
                .startDate(start)
                .status(AppConstants.STATUS_ACTIVE)
                .createDate(start)
                .modifiedDate(start)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .build();

        try {
            T result = supplier.get();

            if (ObjectUtils.isNotEmpty(result)) {
                try {
                    log.setMessageError(objectMapper.writeValueAsString(result));
                } catch (Exception e) {
                    log.setMessageError("---> Serialize error: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            log.setType("ERROR");
            log.setMessageError(e.getMessage());
            log.setStackTrace(ExceptionUtils.getStackTrace(e));
        } finally {
            Date end = new Date();
            log.setEndDate(end);
            log.setTimeSync((end.getTime() - start.getTime()) / 1000.0);
            log.setModifiedDate(end);
            log.setUpdateBy(context.getRequester());

            logSyncDataRepo.save(log);
        }

        return log;
    }

    public LogSyncData logProcessVoid(RequestContext context,
                                      String headerCode, String method, String type,
                                      Runnable runnable) {
        return logProcess(context, headerCode, method, type, () -> {
            runnable.run();
            return null;
        });
    }

}

