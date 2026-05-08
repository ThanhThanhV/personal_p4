/*
package com.xdp.po.quartz_job.core;

import com.xdp.po.config.ScmPoProperties;
import lombok.*;

import java.util.Map;
import java.util.Set;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuartzJobContext {

    String executionId;

    String jobCode;

    String timezone;

    Set<Long> companies;

    Map<String, Object> params;

    boolean manual;

    String uid;

    ScmPoProperties.QuartzJobConfig config;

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

}*/
