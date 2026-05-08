package com.xdp.po.job.job;

import com.xdp.po.job.core.AbstractApplicationJob;
import com.xdp.po.job.core.ApplicationJobContext;
import com.xdp.po.job.service.core.JobLogCleanupService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class JobLogCleanupJob extends AbstractApplicationJob {

    public static final String JOB_CODE = "job-log-cleanup";

    JobLogCleanupService service;

    @Override
    public String jobCode() {
        return JOB_CODE;
    }

    @Override
    protected Set<Long> resolveCompanyIds(ApplicationJobContext context) {
        return Set.of(0L);
    }

    @Override
    protected int doExecute(ApplicationJobContext context, Long companyId) {
        return service.cleanupByJobPolicy();
    }

}