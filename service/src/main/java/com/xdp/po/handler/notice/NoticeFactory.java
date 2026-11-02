package com.xdp.po.handler.notice;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.service.NoticeFailureLogService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class NoticeFactory {

    private final Map<String, NoticeHandler> handlerMap = new ConcurrentHashMap<>();
    private final NoticeFailureLogService noticeFailureLogService;

    public NoticeFactory(List<NoticeHandler> handlers, NoticeFailureLogService noticeFailureLogService) {
        this.noticeFailureLogService = noticeFailureLogService;
        handlers.forEach(h -> {
            log.info("---> Register notice handler: {}", h.getChannel());
            handlerMap.put(h.getChannel(), h);
        });
    }

    public void send(
            RequestContext context,
            NoticeRequest request,
            Set<String> channels
    ) {
        if (ObjectUtils.isEmpty(context) || ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(channels)) {
            log.warn("---> NoticeFactory.send skipped: invalid input");
            return;
        }

        for (String channel : channels) {
            NoticeHandler handler = handlerMap.get(channel);
            if (ObjectUtils.isEmpty(handler)) {
                log.warn("---> No NoticeHandler found for channel {}", channel);
                continue;
            }

            try {
                handler.send(context, request);
            } catch (Exception e) {
                Map<String, Object> data = request.getData() == null ? Map.of() : request.getData();
                String code = Objects.toString(data.get("code"), "UNKNOWN");
                String type = switch (Objects.toString(request.getEntity(), "")) {
                    case "pr_header" -> "PR";
                    case "po_header" -> "PO";
                    default -> Objects.toString(data.get("type"), "NOTICE");
                };
                noticeFailureLogService.logFailure(context, code, type,
                        "NoticeFactory.send(channel=" + channel + ", action=" + request.getAction()
                                + ", rootId=" + data.get("root_id") + ")", e);
            }
        }
    }

}
