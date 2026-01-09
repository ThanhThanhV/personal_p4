package com.xdp.po.handler.notice;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.KeyMapper;
import com.xdp.po.utils.MapUtils;
import io.vertx.core.json.JsonObject;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;

import java.util.*;

@Slf4j
public abstract class AbstractNoticeHandler
        extends BaseNoticeHandler
        implements NoticeHandler {

    @Override
    public void send(RequestContext context, NoticeRequest request) {
        if (ObjectUtils.isEmpty(request) || ObjectUtils.isEmpty(request.getData())) return;

        JsonObject config = loadConfigNotice(context, request);

        if (ObjectUtils.isEmpty(config)) return;

        try {
            processData(context, request, config);
        } catch (Exception e) {
            log.error("---> Send notice error, entity={}, action={}", request.getEntity(), request.getAction(), e);
        }
    }

    protected void processData(RequestContext context,
                               NoticeRequest request,
                               JsonObject config) {

        Set<String> involves = request.getInvolves();
        if (ObjectUtils.isEmpty(involves)) return;

        Map<String, Map<String, Object>> users = getLocaleUsers(context, involves);

        if (ObjectUtils.isEmpty(users)) return;

        List<EventRequest<Map<String, Object>>> events = createNoticeEvents(context, request, config, users);

        if (ObjectUtils.isNotEmpty(events)) {
            publishNotice(context, getNoticeTopic(), events);
        }
    }

    protected List<EventRequest<Map<String, Object>>> createNoticeEvents(
            RequestContext context,
            NoticeRequest request,
            JsonObject templateConfig,
            Map<String, Map<String, Object>> users
    ) {
        List<EventRequest<Map<String, Object>>> events = new ArrayList<>();
        Map<String, Object> mapper = new HashMap<>(request.getData());

        users.forEach((locale, localeUsers) -> {
            JsonObject template = templateConfig.getJsonObject(locale + ApplicationConstants.Symbol.DOT.getValue() + getChannel());

            if (ObjectUtils.isEmpty(template) || ObjectUtils.isEmpty(localeUsers)) return;

            mapUserValue(mapper, localeUsers);

            events.add(createEvent(context, getChannel(), template, localeUsers.keySet(), mapper));
        });

        return events;
    }

    protected EventRequest<Map<String, Object>> createEvent(
            RequestContext context,
            String channel,
            JsonObject template,
            Set<String> toUsers,
            Map<String, Object> mapper) {

        EventRequest<Map<String, Object>> event = new EventRequest<>();
        event.setCompanyId(context.getCompanyId());
        event.setEvent(channel);

        Map<String, Object> payload = new HashMap<>();
        payload.put(KeyMapper.subject.getKey(), MapUtils.replace(mapper, template.getString(KeyMapper.title.getKey())));
        payload.put(KeyMapper.content.getKey(), MapUtils.replace(mapper, template.getString(KeyMapper.content.getKey())));
        payload.put(KeyMapper.to.getKey(), toUsers);
        payload.put(KeyMapper.cid.getKey(), context.getCompanyId());

        event.setPayload(payload);
        return event;
    }

    protected JsonObject loadConfigNotice(RequestContext context,
                                          NoticeRequest request) {
        try {
            String action = request.getAction();
            String entity = request.getEntity();
            String type = request.getType();
            String application = request.getApplication();
            String code = entity + ApplicationConstants.Symbol.DOT.getValue() + type;

            Map<String, Object> result =
                    getConfigApi().getTemplate(code, context.getCompanyId(), action, application);
            return ObjectUtils.isNotEmpty(result) ? JsonObject.mapFrom(result) : null;
        } catch (Exception e) {
            log.error("---> Load notice config error: ", e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private void mapUserValue(Map<String, Object> mapper,
                              Map<String, Object> users) {

        if (ObjectUtils.isEmpty(mapper)) return;

        mapper.replaceAll((k, v) -> {
            Map<String, Object> user = (Map<String, Object>) users.get(String.valueOf(v));
            return ObjectUtils.isNotEmpty(user) ? user.getOrDefault("fullName", v) : v;
        });
    }

}
