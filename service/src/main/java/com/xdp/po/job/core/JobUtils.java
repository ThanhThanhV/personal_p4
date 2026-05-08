package com.xdp.po.job.core;

import org.apache.commons.lang3.exception.ExceptionUtils;

import java.text.SimpleDateFormat;
import java.util.Date;

public final class JobUtils {

    private JobUtils() {
    }

    public static String normalize(String jobCode) {
        return jobCode.toUpperCase().replace("-", "_");
    }

    public static String executionId(String jobCode) {
        return normalize(jobCode)
                + "_"
                + new SimpleDateFormat("yyyyMMddHHmmssSSS").format(new Date());
    }

    public static String lockKey(String jobCode) {
        return "job:" + jobCode;
    }

    public static String stackTrace(Throwable e) {
        return ExceptionUtils.getStackTrace(e);
    }

    public static Throwable rootCause(Throwable e) {
        Throwable result = e;

        while (result.getCause() != null && result.getCause() != result) {
            result = result.getCause();
        }

        return result;
    }

}