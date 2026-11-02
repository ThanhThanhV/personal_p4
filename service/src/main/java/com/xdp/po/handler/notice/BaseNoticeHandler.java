package com.xdp.po.handler.notice;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.notice.share.NoticeConfigShare;
import com.xdp.user.share.UserService;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
@Component
@Slf4j
public class BaseNoticeHandler {

    @Value("${nspace.notice:notice}")
    private String noticeTopic;

    protected UserService getUserService() {
        return StaticContextAccessor.getBean(UserService.class);
    }

    protected NoticeConfigShare getConfigApi() {
        return StaticContextAccessor.getBean(NoticeConfigShare.class);
    }

    protected Map<String, Map<String, Object>> getLocaleUsers(RequestContext context, Set<String> userIds) {
        try {
            return getUserService().getLocaleUsers(context.getCompanyId(), context.getRequester(), userIds);
        } catch (Exception error) {
            throw new IllegalStateException("Cannot load notice recipients: " + error, error);
        }
    }

    protected void publishNotice(
            RequestContext context,
            String topic,
            List<EventRequest<Map<String, Object>>> events
    ) {
        EventPublish publisher = StaticContextAccessor.getBean(EventPublish.class);
        events.forEach(e -> publisher.publish(topic, context.getCompanyId(), e));
    }

}
