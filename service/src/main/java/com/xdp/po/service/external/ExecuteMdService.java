package com.xdp.po.service.external;

import com.xdp.lib.dto.RequestContext;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Slf4j
@Service
public class ExecuteMdService extends AbstractExternalService {

    @Value("${nspace.service.md.URL:nothing}")
    private String baseUrl;

    @Value("${nspace.service.md.key:nothing}")
    private String serviceKey;

    public ExecuteMdService(RedissonClient redissonClient) {
        super(redissonClient);
    }

    @Override
    protected String serviceName() {
        return "MD-SERVICE";
    }

    @Override
    protected String serviceBaseUrl() {
        return baseUrl;
    }

    @Override
    protected HttpHeaders buildHeaders(RequestContext context) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(context.getCompanyId()));
        headers.set("uid", context.getRequester());
        headers.set("key", serviceKey);
        return headers;
    }

    @Getter
    public enum MdContextPath {
        TEMPLATE("TEMPLATE_DATA_BY_GROUP", "/md/template/data-by-group");

        private final String key;
        private final String path;

        MdContextPath(String key, String path) {
            this.key = key;
            this.path = path;
        }

    }

    public Map<String, Object> getTemplateDataByGroup(
            RequestContext context,
            String group
    ) {
        return getTemplateDataByGroup(context, group, this.application);
    }

    public Map<String, Object> getTemplateDataByGroup(
            RequestContext context,
            String group,
            String application
    ) {
        if (ObjectUtils.isEmpty(application)) {
            application = this.application;
        }

        MdContextPath api = MdContextPath.TEMPLATE;

        // build URL
        String url = UriComponentsBuilder
                .fromHttpUrl(serviceBaseUrl())
                .path(api.getPath())
                .queryParam("group", group)
                .queryParam("apps", application)
                .build()
                .toUriString();

        // fetch
        List<Map<String, Object>> list = fetch(context, url, HttpMethod.GET, null,
                new ParameterizedTypeReference<>() {
                }
        );

        if (ObjectUtils.isEmpty(list)) {
            return null;
        }

        return pickEffective(list);
    }

    public static Map<String, Object> pickEffective(List<Map<String, Object>> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }

        long now = System.currentTimeMillis();

        return list.stream()
                .map(m -> {
                    Object v = m.get("effectiveDate");
                    Long epoch = null;

                    if (v instanceof Number) {
                        epoch = ((Number) v).longValue();
                    } else if (v instanceof Date) {
                        epoch = ((Date) v).getTime();
                    } else if (v instanceof String s) {
                        try {
                            epoch = Instant.parse(s).toEpochMilli();
                        } catch (Exception e) {
                            try {
                                epoch = LocalDate.parse(s)
                                        .atStartOfDay(ZoneId.systemDefault())
                                        .toInstant()
                                        .toEpochMilli();
                            } catch (Exception ignore) {
                            }
                        }
                    }
                    return epoch == null ? null : Map.entry(epoch, m);
                })
                .filter(Objects::nonNull)
                .filter(e -> e.getKey() <= now)
                .max(Comparator.comparingLong(Map.Entry::getKey))
                .map(Map.Entry::getValue)
                .orElse(null);
    }

}