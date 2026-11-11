package com.xdp.po.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.service.PurOrgService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Consume broadcast "sync-to-app" từ md-service (topic {@code sync-to-app.scm-po-service}) cho
 * entity {@code pur_org} — chiều md-service → scm-po-service.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PurOrgMdSyncHandler {

    private static final String ENTITY_PUR_ORG = "pur_org";

    private final PurOrgService purOrgService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "${xdp.md.sync-to-app-topic:sync-to-app.scm-po-service}",
            groupId = "${spring.kafka.consumer.group-id:scm-po-service}")
    @Transactional
    public void onMessage(String message) {
        try {
            JsonNode root = objectMapper.readTree(message);
            JsonNode payload = root.path("payload");

            String entity = payload.path("entity").asText(null);
            if (!ENTITY_PUR_ORG.equals(entity)) {
                log.debug("sync-to-app skip: entity={} khong phai pur_org, bo qua", entity);
                return;
            }

            Long companyId = payload.hasNonNull("companyId") ? payload.get("companyId").asLong() : null;
            JsonNode dataNode = payload.path("data");
            if (companyId == null || dataNode.isMissingNode() || dataNode.isNull()) {
                log.warn("pur_org sync-to-app skip: missing companyId/data, payload={}", payload);
                return;
            }

            String action = payload.path("action").asText(null);
            log.info("pur_org sync-to-app received: companyId={}, action={}, code={}",
                    companyId, action, dataNode.path("code").asText(null));

            Map<String, Object> data = toMap(dataNode);
            purOrgService.syncFromMd(companyId, data);
        } catch (Exception ex) {
            log.error("pur_org sync-to-app parse/handle failed, dropped: {}", ex.getMessage(), ex);
        }
    }

    private Map<String, Object> toMap(JsonNode dataNode) {
        Map<String, Object> data = new HashMap<>();
        Iterator<String> fieldNames = dataNode.fieldNames();
        while (fieldNames.hasNext()) {
            String field = fieldNames.next();
            JsonNode value = dataNode.get(field);
            data.put(field, objectMapper.convertValue(value, Object.class));
        }
        return data;
    }
}

