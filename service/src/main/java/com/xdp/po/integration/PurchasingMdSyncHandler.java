package com.xdp.po.integration;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.po.service.PurGroupService;
import com.xdp.po.service.PurOrgService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class PurchasingMdSyncHandler {

    private static final String PUR_ORG = "pur_org";

    private static final String PUR_GROUP = "pur_group";

    private static final TypeReference<Map<String, Object>> DATA_TYPE = new TypeReference<>() {
    };

    private final PurOrgService purOrgService;

    private final PurGroupService purGroupService;

    private final PurchasingCategorySyncService categorySyncService;

    private final ObjectMapper objectMapper;

    // Một consumer cho cả hai danh mục: cùng group Kafka sẽ chia bản tin giữa các listener.
    @KafkaListener(topics = "${xdp.md.sync-to-app-topic:sync-to-app.scm-po-service}",
            groupId = "${spring.kafka.consumer.group-id:scm-po-service}")
    public void onMessage(String message) throws JsonProcessingException {
        JsonNode payload = objectMapper.readTree(message).path("payload");
        String entity = payload.path("entity").asText();
        if (!PUR_ORG.equals(entity) && !PUR_GROUP.equals(entity) && !"scm_category".equals(entity)) {
            return;
        }

        long companyId = payload.path("companyId").asLong();
        JsonNode dataNode = payload.path("data");
        if ("scm_category".equals(entity)) {
            String type = dataNode.path("type").asText();
            if ("pur-type".equals(type) || "pur-delivery".equals(type)) {
                // Broadcast MD có cả trường CategoryInfo phẳng để phục vụ các consumer legacy.
                CategoryDetailsDTO category = objectMapper.readerFor(CategoryDetailsDTO.class)
                        .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(dataNode.toString());
                categorySyncService.sync(companyId, category);
            }
            return;
        }
        if (companyId <= 0 || !dataNode.isObject() || dataNode.path("id").asLong() <= 0
                || dataNode.path("code").asText().isBlank()) {
            throw new IllegalArgumentException("Invalid MD purchasing sync payload: " + entity);
        }

        // Để lỗi parse/lưu tới Kafka error handler, tránh xác nhận thành công khi chưa ghi.
        Map<String, Object> data = objectMapper.convertValue(dataNode, DATA_TYPE);
        if (PUR_ORG.equals(entity)) {
            purOrgService.syncFromMd(companyId, data);
        } else {
            purGroupService.syncFromMd(companyId, data);
        }
    }
}
