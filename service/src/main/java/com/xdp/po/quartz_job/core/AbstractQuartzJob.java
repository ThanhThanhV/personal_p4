/*
package com.xdp.po.quartz_job.core;

import com.xdp.po.config.ScmPoProperties;
import com.xdp.po.job.model.JobExecutionLog;
import com.xdp.po.quartz_job.service.core.JobExecutionLogService;
import lombok.extern.slf4j.Slf4j;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Slf4j
public abstract class AbstractQuartzJob extends QuartzJobBean implements DynamicQuartzJob {

    @Autowired
    protected ScmPoProperties properties;

    @Autowired
    protected JobExecutionLogService logService;

    @Override
    protected final void executeInternal(JobExecutionContext quartzContext) throws JobExecutionException {
        ScmPoProperties.QuartzJobConfig config = properties.getQuartzJob(jobCode());

        if (config == null || !config.isEnabled()) {
            log.info("[QuartzJob] Disabled or config not found, jobCode={}", jobCode());
            return;
        }

        JobDataMap dataMap = quartzContext.getMergedJobDataMap();

        boolean manual = dataMap.getBoolean("manual");

        Long manualCompanyId = dataMap.containsKey("companyId")
                ? dataMap.getLong("companyId")
                : null;

        String uid = dataMap.getString("uid");

        Set<Long> companies = resolveCompanies(config, manual, manualCompanyId);

        if (companies == null || companies.isEmpty()) {
            log.warn("[QuartzJob] Empty companies, jobCode={}", jobCode());
            return;
        }

        Map<String, Object> params = new HashMap<>();
        if (config.getParams() != null) {
            params.putAll(config.getParams());
        }

        if (manual && uid != null && !uid.isBlank()) {
            params.put("updateBy", uid);
        }

        QuartzJobContext context = QuartzJobContext.builder()
                .executionId(QuartzJobUtils.executionId(jobCode()))
                .jobCode(jobCode())
                .timezone(config.getTimezone())
                .companies(companies)
                .params(params)
                .manual(manual)
                .uid(uid)
                .config(config)
                .build();

        int maxAttempts = resolveMaxAttempts(config);
        long delayMs = resolveDelayMs(config);

        for (Long companyId : companies) {
            runCompany(context, companyId, maxAttempts, delayMs);
        }
    }

    private void runCompany(
            QuartzJobContext context,
            Long companyId,
            int maxAttempts,
            long delayMs
    ) {
        Exception lastException = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            JobExecutionLog logEntity = logService.start(
                    context,
                    companyId,
                    attempt,
                    maxAttempts
            );

            try {
                if (shouldSkip(context, companyId)) {
                    logService.skipped(logEntity, "Skipped by condition");
                    return;
                }

                int totalRecords = doExecute(context, companyId);

                logService.success(logEntity, totalRecords);

                return;

            } catch (Exception e) {
                lastException = e;

                boolean retryable = attempt < maxAttempts && shouldRetry(e);

                if (retryable) {
                    logService.retrying(logEntity, e);
                    sleep(delayMs);
                    continue;
                }

                logService.failed(logEntity, e);
                break;
            }
        }

        if (lastException != null) {
            log.error("[QuartzJob] Failed jobCode={}, companyId={}",
                    jobCode(),
                    companyId,
                    lastException);
        }
    }

    protected boolean shouldRetry(Exception e) {
        Throwable root = getRootCause(e);

        String message = root.getMessage();
        String lowerMessage = message == null ? "" : message.toLowerCase();

        String className = root.getClass().getName().toLowerCase();

        return className.contains("timeout")
                || className.contains("deadlock")
                || className.contains("lockacquisition")
                || className.contains("cannotacquirelock")
                || className.contains("connection")
                || lowerMessage.contains("timeout")
                || lowerMessage.contains("deadlock")
                || lowerMessage.contains("could not acquire")
                || lowerMessage.contains("connection")
                || lowerMessage.contains("connection reset")
                || lowerMessage.contains("connection refused");
    }

    private Throwable getRootCause(Throwable e) {
        Throwable result = e;

        while (result.getCause() != null && result.getCause() != result) {
            result = result.getCause();
        }

        return result;
    }

    protected boolean shouldSkip(QuartzJobContext context, Long companyId) {
        return false;
    }

    private Set<Long> resolveCompanies(
            ScmPoProperties.QuartzJobConfig config,
            boolean manual,
            Long companyId
    ) {
        if (manual && companyId != null && companyId > 0) {
            return Set.of(companyId);
        }

        return config.getCompanies();
    }

    private int resolveMaxAttempts(ScmPoProperties.QuartzJobConfig config) {
        if (config.getRetry() == null || !config.getRetry().isEnabled()) {
            return 1;
        }
        return Math.max(config.getRetry().getMaxAttempts(), 1);
    }

    private long resolveDelayMs(ScmPoProperties.QuartzJobConfig config) {
        if (config.getRetry() == null || !config.getRetry().isEnabled()) {
            return 0;
        }
        return Math.max(config.getRetry().getDelayMs(), 0);
    }

    private void sleep(long delayMs) {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    protected abstract int doExecute(QuartzJobContext context, Long companyId) throws Exception;

}*/
