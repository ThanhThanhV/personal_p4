/*
package com.xdp.po.quartz_job.core;

import org.apache.commons.lang3.exception.ExceptionUtils;

import java.text.SimpleDateFormat;
import java.time.Instant;

public final class QuartzJobUtils {

    private QuartzJobUtils() {
    }

    public static String jobName(String jobCode) {
        return normalize(jobCode) + "_JOB";
    }

    public static String triggerName(String jobCode) {
        return normalize(jobCode) + "_TRIGGER";
    }

    public static String groupName(String jobCode) {
        return normalize(jobCode);
    }

    public static String executionId(String jobCode) {
        return normalize(jobCode) + "_" + new SimpleDateFormat("yyyyMMddHHmmssSSS").format(new Instant());
    }

    public static String stackTrace(Throwable e) {
        return ExceptionUtils.getStackTrace(e);
    }

    private static String normalize(String jobCode) {
        return jobCode.toUpperCase().replace("-", "_");
    }

}*/
