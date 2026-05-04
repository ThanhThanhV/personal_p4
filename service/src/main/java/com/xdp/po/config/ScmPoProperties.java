package com.xdp.po.config;

import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
// Khong dung @Component ---> Khi da co @EnableConfigurationProperties(ScmPoProperties.class) ở @SpringBootApplication
@ConfigurationProperties(prefix = "nspace")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ScmPoProperties {

    String gatewayPrefix = "/xdp/scm-po";

    Map<String, BusinessConfig> businessConfigMap = new HashMap<>();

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

    public ApplicationConstants.ActionType getAction(String bizType, Long cid) {
        BusinessConfig cfg = businessConfigMap.get(bizType.toLowerCase());
        return cfg != null ? cfg.getAction(cid) : null;
    }

}