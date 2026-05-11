/*
package com.xdp.po.quartz_job.service.core;

import com.xdp.po.config.ScmPoProperties;
import com.xdp.po.job.repo.JobExecutionLogRepo;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Instant;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class JobLogCleanupService {

    JobExecutionLogRepo repo;

    ScmPoProperties properties;

    @Transactional
    public int cleanupByJobPolicy() {
        int totalDeleted = 0;

        Map<String, ScmPoProperties.QuartzJobConfig> jobs = properties.getQuartzJobs();

        if (ObjectUtils.isEmpty(jobs)) {
            return 0;
        }

        for (Map.Entry<String, ScmPoProperties.QuartzJobConfig> entry : jobs.entrySet()) {
            String jobCode = entry.getKey();
            ScmPoProperties.QuartzJobConfig jobConfig = entry.getValue();

            if (ObjectUtils.isEmpty(jobConfig) || ObjectUtils.isEmpty(jobConfig.getCompanies())) {
                continue;
            }

            int retentionDays = resolveRetentionDays(jobConfig);
            ZoneId zoneId = ZoneId.of(jobConfig.getTimezone());

            Instant beforeDate = Instant.from(
                    LocalDate.now(zoneId)
                            .minusDays(retentionDays)
                            .atStartOfDay(zoneId)
                            .toInstant()
            );

            int deleted = repo.deleteBeforeByJobCodeAndCompanyIds(
                    jobConfig.getCompanies(),
                    jobCode,
                    beforeDate
            );

            totalDeleted += deleted;

            log.info("---> [JobLogCleanup] jobCode={}, companies={}, retentionDays={}, deleted={}",
                    jobCode,
                    jobConfig.getCompanies(),
                    retentionDays,
                    deleted);
        }

        return totalDeleted;
    }

    private int resolveRetentionDays(ScmPoProperties.QuartzJobConfig jobConfig) {
        if (jobConfig.getLog() == null || jobConfig.getLog().getRetentionDays() <= 0) {
            return properties.getQuartz()
                    .getLogCleanup()
                    .getDefaultRetentionDays();
        }

        return jobConfig.getLog().getRetentionDays();
    }

}*/
