/*
package com.xdp.po.quartz_job.job.core;

import com.xdp.po.config.ScmPoProperties;
import com.xdp.po.quartz_job.service.core.JobLogCleanupService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.springframework.scheduling.quartz.QuartzJobBean;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@DisallowConcurrentExecution
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SystemJobLogCleanupJob extends QuartzJobBean {

    JobLogCleanupService service;

    ScmPoProperties properties;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        if (!properties.getQuartz().getLogCleanup().isEnabled()) {
            return;
        }

        service.cleanupByJobPolicy();
    }

}*/
