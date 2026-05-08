/*
package com.xdp.po.quartz_job.scheduler;

import com.xdp.po.config.ScmPoProperties;
import com.xdp.po.quartz_job.core.DynamicQuartzJob;
import com.xdp.po.quartz_job.core.QuartzJobUtils;
import com.xdp.po.quartz_job.job.core.SystemJobLogCleanupJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.quartz.*;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.TimeZone;

@Slf4j
@Component
@RequiredArgsConstructor
public class QuartzJobRegistrar {

    private final Scheduler scheduler;

    private final ScmPoProperties properties;

    private final List<DynamicQuartzJob> jobs;

    public void registerAll() throws SchedulerException {
        if (ObjectUtils.isEmpty(jobs)) {
            log.info("---> [Quartz] No dynamic quartz jobs found");
            return;
        }

        for (DynamicQuartzJob job : jobs) {
            registerBusinessJob(job);
        }

        registerCleanupJob();
    }

    @SuppressWarnings("unchecked")
    private void registerBusinessJob(DynamicQuartzJob dynamicJob) throws SchedulerException {
        String jobCode = dynamicJob.jobCode();

        ScmPoProperties.QuartzJobConfig config = properties.getQuartzJob(jobCode);

        if (ObjectUtils.isEmpty(config) || !config.isEnabled()) {
            log.info("---> [Quartz] Skip disabled/missing jobCode={}", jobCode);
            return;
        }

        if (ObjectUtils.isEmpty(config.getCron())) {
            log.warn("---> [Quartz] Skip empty cron jobCode={}", jobCode);
            return;
        }

        if (!CronExpression.isValidExpression(config.getCron())) {
            log.error("---> [Quartz] Invalid cron jobCode={}, cron={}", jobCode, config.getCron());
            return;
        }

        Class<? extends Job> jobClass = (Class<? extends Job>) dynamicJob.getClass();

        JobKey jobKey = JobKey.jobKey(
                QuartzJobUtils.jobName(jobCode),
                QuartzJobUtils.groupName(jobCode)
        );

        TriggerKey triggerKey = TriggerKey.triggerKey(
                QuartzJobUtils.triggerName(jobCode),
                QuartzJobUtils.groupName(jobCode)
        );

        JobDetail jobDetail = JobBuilder.newJob(jobClass)
                .withIdentity(jobKey)
                .storeDurably()
                .build();

        Trigger trigger = TriggerBuilder.newTrigger()
                .forJob(jobDetail)
                .withIdentity(triggerKey)
                .withSchedule(
                        CronScheduleBuilder
                                .cronSchedule(config.getCron())
                                .inTimeZone(TimeZone.getTimeZone(config.getTimezone()))
                                .withMisfireHandlingInstructionDoNothing()
                )
                .build();

        if (scheduler.checkExists(jobKey)) {
            scheduler.deleteJob(jobKey);
        }

        scheduler.scheduleJob(jobDetail, trigger);

        log.info("---> [Quartz] Registered business jobCode={}, cron={}", jobCode, config.getCron());
    }

    private void registerCleanupJob() throws SchedulerException {
        ScmPoProperties.LogCleanupConfig config = properties.getQuartz().getLogCleanup();

        if (ObjectUtils.isEmpty(config) || !config.isEnabled()) {
            log.info("---> [Quartz] System log cleanup disabled");
            return;
        }

        if (!CronExpression.isValidExpression(config.getCron())) {
            log.error("---> [Quartz] Invalid cleanup cron={}", config.getCron());
            return;
        }

        JobKey jobKey = JobKey.jobKey(
                "SYSTEM_JOB_LOG_CLEANUP_JOB",
                "SYSTEM"
        );

        TriggerKey triggerKey = TriggerKey.triggerKey(
                "SYSTEM_JOB_LOG_CLEANUP_TRIGGER",
                "SYSTEM"
        );

        JobDetail jobDetail = JobBuilder.newJob(SystemJobLogCleanupJob.class)
                .withIdentity(jobKey)
                .storeDurably()
                .build();

        Trigger trigger = TriggerBuilder.newTrigger()
                .forJob(jobDetail)
                .withIdentity(triggerKey)
                .withSchedule(
                        CronScheduleBuilder
                                .cronSchedule(config.getCron())
                                .inTimeZone(TimeZone.getTimeZone(config.getTimezone()))
                                .withMisfireHandlingInstructionDoNothing()
                )
                .build();

        if (scheduler.checkExists(jobKey)) {
            scheduler.deleteJob(jobKey);
        }

        scheduler.scheduleJob(jobDetail, trigger);

        log.info("---> [Quartz] Registered system cleanup job, cron={}", config.getCron());
    }

}*/
