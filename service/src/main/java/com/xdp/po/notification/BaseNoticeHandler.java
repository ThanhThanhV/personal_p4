package com.xdp.po.notification;

import com.xdp.config.share.ConfigApi;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.user.share.UserService;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Component
@Slf4j
public class BaseNoticeHandler {

    @Getter
    @Value("${nspace.notice:notice}")
    public String noticeTopic;


    public Map<String, Map<String, Object>> getLocaleUsers(Long cid, String uid, Set<String> userIds) {
        Map<String, Map<String, Object>> result = new HashMap<>();
        try {
            result = getUserService().getLocaleUsers(cid, uid, userIds);
        } catch (Exception ex) {
            log.error(ex.getMessage(), ex);
        }
        return result;
    }


    protected UserService getUserService() {
        return StaticContextAccessor.getBean(UserService.class);
    }

    protected ConfigApi getConfigApi() {
        return StaticContextAccessor.getBean(ConfigApi.class);
    }


}
