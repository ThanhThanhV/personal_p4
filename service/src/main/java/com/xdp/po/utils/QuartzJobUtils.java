package com.xdp.po.utils;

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

    private static String normalize(String jobCode) {
        return jobCode.toUpperCase().replace("-", "_");
    }

}