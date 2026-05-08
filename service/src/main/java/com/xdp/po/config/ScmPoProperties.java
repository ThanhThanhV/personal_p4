package com.xdp.po.config;

import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.*;

@Getter
@Setter
// Khong dung @Component ---> Khi da co @EnableConfigurationProperties(ScmPoProperties.class) ở @SpringBootApplication
@ConfigurationProperties(prefix = "nspace")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScmPoProperties {

    String gatewayPrefix = "/xdp/scm-po";

    Map<String, BusinessConfig> businessConfigMap = new HashMap<>();

    JobsConfig jobs = new JobsConfig();

    @Setter
    @Getter
    public static class BusinessConfig {
        // Map<cid, action>
        private Map<Long, ApplicationConstants.ActionType> actions = new HashMap<>();

        // Lay action cua 1 companyId
        public ApplicationConstants.ActionType getAction(Long cid) {
            return actions.get(cid);
        }

        // Check action
        public boolean isAction(Long cid, ApplicationConstants.ActionType action) {
            return action == actions.get(cid);
        }

        // Check companyId co ton tai khong
        public boolean contains(Long cid) {
            return actions.containsKey(cid);
        }
    }

    public boolean isAllowed(String businessType, Long cid, ApplicationConstants.ActionType action) {
        BusinessConfig cfg = businessConfigMap.get(businessType.toLowerCase());
        if (cfg == null) return false;

        return cfg.isAction(cid, action);
    }

    @Getter
    @Setter
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class JobsConfig {
        JobConfig defaults = new JobConfig();

        Map<String, JobConfig> configs = new HashMap<>();
    }

    @Getter
    @Setter
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class JobConfig {
        Boolean enabled;

        String cron;

        String timezone;

        List<Long> ignoreCompanies;

        LockConfig lock;

        RetryConfig retry;

        JobLogConfig log;

        Map<String, Object> params;

        public boolean enabledValue() {
            return enabled == null || Boolean.TRUE.equals(enabled);
        }

        public boolean isIgnoredCompany(Long companyId) {
            return companyId != null
                    && ignoreCompanies != null
                    && ignoreCompanies.contains(companyId);
        }

        public String getParamAsString(String key, String defaultValue) {
            if (params == null || !params.containsKey(key)) {
                return defaultValue;
            }

            Object value = params.get(key);
            return value == null ? defaultValue : String.valueOf(value);
        }

        public Integer getParamAsInteger(String key, Integer defaultValue) {
            if (params == null || !params.containsKey(key)) {
                return defaultValue;
            }

            Object value = params.get(key);
            if (value == null) return defaultValue;

            try {
                return Integer.parseInt(String.valueOf(value));
            } catch (Exception e) {
                return defaultValue;
            }
        }

        public static JobConfig merge(JobConfig defaults, JobConfig override) {
            JobConfig result = new JobConfig();

            JobConfig base = defaults == null ? new JobConfig() : defaults;
            JobConfig over = override == null ? new JobConfig() : override;

            result.enabled = over.enabled != null ? over.enabled : nvl(base.enabled, true);
            result.cron = over.cron != null ? over.cron : base.cron;
            result.timezone = over.timezone != null ? over.timezone : nvl(base.timezone, "Asia/Ho_Chi_Minh");

            result.ignoreCompanies = over.ignoreCompanies != null
                    ? new ArrayList<>(over.ignoreCompanies)
                    : new ArrayList<>(nvl(base.ignoreCompanies, Collections.emptyList()));

            result.lock = LockConfig.merge(base.lock, over.lock);
            result.retry = RetryConfig.merge(base.retry, over.retry);
            result.log = JobLogConfig.merge(base.log, over.log);

            result.params = new HashMap<>();
            if (base.params != null) {
                result.params.putAll(base.params);
            }
            if (over.params != null) {
                result.params.putAll(over.params);
            }

            return result;
        }
    }

    @Getter
    @Setter
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class LockConfig {
        Long waitTimeSeconds;

        Long leaseTimeSeconds;

        Integer retryAttempts;

        Long retryDelayMs;

        public static LockConfig merge(LockConfig defaults, LockConfig override) {
            LockConfig result = new LockConfig();

            result.waitTimeSeconds = getValue(
                    defaults == null ? null : defaults.waitTimeSeconds,
                    override == null ? null : override.waitTimeSeconds,
                    0L
            );

            result.leaseTimeSeconds = getValue(
                    defaults == null ? null : defaults.leaseTimeSeconds,
                    override == null ? null : override.leaseTimeSeconds,
                    1800L
            );

            result.retryAttempts = getValue(
                    defaults == null ? null : defaults.retryAttempts,
                    override == null ? null : override.retryAttempts,
                    3
            );

            result.retryDelayMs = getValue(
                    defaults == null ? null : defaults.retryDelayMs,
                    override == null ? null : override.retryDelayMs,
                    2000L
            );

            return result;
        }
    }

    @Getter
    @Setter
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class RetryConfig {
        Boolean enabled;

        Integer maxAttempts;

        Long delayMs;

        public boolean enabledValue() {
            return Boolean.TRUE.equals(enabled);
        }

        public static RetryConfig merge(RetryConfig defaults, RetryConfig override) {
            RetryConfig result = new RetryConfig();

            result.enabled = getValue(
                    defaults == null ? null : defaults.enabled,
                    override == null ? null : override.enabled,
                    false
            );

            result.maxAttempts = getValue(
                    defaults == null ? null : defaults.maxAttempts,
                    override == null ? null : override.maxAttempts,
                    1
            );

            result.delayMs = getValue(
                    defaults == null ? null : defaults.delayMs,
                    override == null ? null : override.delayMs,
                    0L
            );

            return result;
        }
    }

    @Getter
    @Setter
    @FieldDefaults(level = AccessLevel.PRIVATE)
    public static class JobLogConfig {
        Integer retentionDays;

        public static JobLogConfig merge(JobLogConfig defaults, JobLogConfig override) {
            JobLogConfig result = new JobLogConfig();

            result.retentionDays = getValue(
                    defaults == null ? null : defaults.retentionDays,
                    override == null ? null : override.retentionDays,
                    90
            );

            return result;
        }
    }

    public JobConfig getJob(String jobCode) {
        if (jobCode == null || jobs == null || jobs.configs == null) {
            return null;
        }

        JobConfig override = jobs.configs.get(jobCode.toLowerCase());
        if (override == null) {
            return null;
        }

        return JobConfig.merge(jobs.defaults, override);
    }

    public Map<String, JobConfig> getMergedJobConfigs() {
        Map<String, JobConfig> result = new HashMap<>();

        if (jobs == null || jobs.configs == null) {
            return result;
        }

        jobs.configs.forEach((jobCode, config) ->
                result.put(jobCode, JobConfig.merge(jobs.defaults, config))
        );

        return result;
    }

    private static <T> T nvl(T value, T defaultValue) {
        return value != null ? value : defaultValue;
    }

    private static <T> T getValue(T defaults, T override, T fallback) {
        if (override != null) {
            return override;
        }

        if (defaults != null) {
            return defaults;
        }

        return fallback;
    }

}