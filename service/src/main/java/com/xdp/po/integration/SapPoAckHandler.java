package com.xdp.po.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.repository.PoHeaderRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * #5.1 — Consume ack số PO SAP (EBELN) từ connector sau {@code CREATE_PO} → ghi {@code PoHeader.sapPoNumber}
 * (write-back, thay placeholder P2.4). Topic {@code scm-po-service-sap-po-acked}, payload envelope:
 * <pre>{ companyId, payload:{ poCode, sapPoNumber, status, errorMessage? } }</pre>
 * Chỉ ghi khi {@code status=SUCCESS}. Lỗi parse/không tìm thấy PO → log + drop (không block partition).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SapPoAckHandler {

    private final PoHeaderRepo poHeaderRepo;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "${xdp.sap.po-ack-topic:scm-po-service-sap-po-acked}",
            groupId = "${spring.kafka.consumer.group-id:scm-po-service}")
    @Transactional
    public void onAck(String message) {
        try {
            JsonNode root = objectMapper.readTree(message);
            Long companyId = root.hasNonNull("companyId") ? root.get("companyId").asLong() : null;
            JsonNode p = root.path("payload");
            String poCode = p.path("poCode").asText(null);
            String sapPoNumber = p.path("sapPoNumber").asText(null);
            String status = p.path("status").asText(null);
            if (!"SUCCESS".equals(status) || poCode == null || sapPoNumber == null || companyId == null) {
                log.warn("sap-po-acked skip: status={} poCode={} sapPo={} cid={}", status, poCode, sapPoNumber, companyId);
                return;
            }
            poHeaderRepo.findByCompanyIdAndCode(companyId, poCode).ifPresentOrElse(po -> {
                po.setSapPoNumber(sapPoNumber);
                poHeaderRepo.save(po);
                log.info("PO EBELN write-back: poCode={} -> sapPoNumber={}", poCode, sapPoNumber);
            }, () -> log.warn("sap-po-acked: PO không tồn tại poCode={} cid={}", poCode, companyId));
        } catch (Exception ex) {
            log.error("sap-po-acked parse/handle failed, dropped: {}", ex.getMessage(), ex);
        }
    }
}
