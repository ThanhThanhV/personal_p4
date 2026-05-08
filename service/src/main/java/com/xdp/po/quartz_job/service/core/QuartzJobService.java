/*
package com.xdp.po.quartz_job.service.core;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.config.ScmPoProperties;
import com.xdp.po.quartz_job.core.QuartzJobUtils;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.quartz.JobDataMap;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class QuartzJobService {

    Scheduler scheduler;

    ScmPoProperties properties;

    public void runNow(String jobCode, Long cid, String uid) throws SchedulerException {
        ScmPoProperties.QuartzJobConfig config = properties.getQuartzJob(jobCode);

        if (config == null) {
            throw new BusinessException("Job config not found: " + jobCode);
        }

        if (!config.isEnabled()) {
            throw new BusinessException("Job disabled: " + jobCode);
        }

        if (cid == null || cid <= 0) {
            throw new BusinessException("Invalid cid");
        }

        if (config.getCompanies() == null || !config.getCompanies().contains(cid)) {
            throw new BusinessException("Company is not allowed to run this job");
        }

        JobKey jobKey = JobKey.jobKey(
                QuartzJobUtils.jobName(jobCode),
                QuartzJobUtils.groupName(jobCode)
        );

        if (!scheduler.checkExists(jobKey)) {
            throw new BusinessException("Job not found in scheduler: " + jobCode);
        }

        JobDataMap dataMap = new JobDataMap();
        dataMap.put("manual", true);
        dataMap.put("cid", cid);
        dataMap.put("uid", uid);

        scheduler.triggerJob(jobKey, dataMap);
    }

    public void pause(String jobCode) throws SchedulerException {
        scheduler.pauseJob(toJobKey(jobCode));
    }

    public void resume(String jobCode) throws SchedulerException {
        scheduler.resumeJob(toJobKey(jobCode));
    }

    private JobKey toJobKey(String jobCode) {
        return JobKey.jobKey(
                QuartzJobUtils.jobName(jobCode),
                QuartzJobUtils.groupName(jobCode)
        );
    }

}*/
