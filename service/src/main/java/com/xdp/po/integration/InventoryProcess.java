package com.xdp.po.integration;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.service.LogSyncDataService;
import com.xdp.po.utils.ApplicationConstants;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class InventoryProcess {

    @Value("${nspace.publish-handler.topic-sync.inventory.po:scm-inv-service-sync-po}")
    String inventoryTopic;

    @Autowired
    EventPublish eventPublish;

    @Autowired
    LogSyncDataService logSyncDataService;

    @Transactional(readOnly = true)
    public void syncInventory(
            RequestContext context,
            GrHeaderDTO header,
            List<GrTransactionDTO> transactions
    ) {
        log.info("[InventoryProcess] Called syncInventory - companyId: {}, headerId: {}, headerCode: {}, transactionCount: {}",
                context != null ? context.getCompanyId() : null,
                header != null ? header.getId() : null,
                header != null ? header.getCode() : null,
                transactions != null ? transactions.size() : 0);
        syncToInventory(context, header, transactions, GrHeader.class.getSimpleName());
    }

    private void syncToInventory(
            RequestContext context,
            GrHeaderDTO header,
            List<GrTransactionDTO> transactions,
            String eventName
    ) {
        String headerCode = header != null ? header.getCode() : "null";
        Long companyId = context != null ? context.getCompanyId() : null;
        int txCount = transactions != null ? transactions.size() : 0;

        log.info("[InventoryProcess] Preparing to publish event '{}' to topic '{}' - companyId: {}, headerCode: {}, transactionCount: {}",
                eventName, inventoryTopic, companyId, headerCode, txCount);
        try {
            Map<String, Object> data = new HashMap<>();
            data.put("transactions", transactions);
            data.put("header", header);

            EventRequest<?> eventRequest = EventRequest.builder()
                    .companyId(companyId)
                    .event(eventName)
                    .payload(data)
                    .build();

            Runnable publish = () -> {
                try {
                    eventPublish.publish(inventoryTopic, companyId, eventRequest);
                    log.info("Published inventory event: companyId={} grCode={}", companyId, headerCode);
                } catch (Exception error) {
                    // Co synced da duoc reset false truoc commit; chi kho moi xac nhan thanh cong.
                    log.error("Inventory publish failed: companyId={} grCode={}", companyId, headerCode, error);
                    if (logSyncDataService != null) {
                        LogSyncData entry = LogSyncData.of(context, headerCode, "GR_INVENTORY_PUBLISH",
                                ApplicationConstants.BusinessType.GR_PO.getValue(),
                                ApplicationConstants.LogSyncDataStatus.ERROR.name());
                        entry.setEndDate(Instant.now());
                        entry.setMessageError(error.getMessage());
                        logSyncDataService.saveLog(entry);
                    }
                }
            };
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                // Kho phai doc duoc GR da duyet, khong nhan event truoc commit PO.
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                publish.run();
                            }
                        });
            } else {
                publish.run();
            }
        } catch (Exception e) {
            log.error("[InventoryProcess] Error publishing event '{}' to topic '{}' for headerCode: {} - Error: {}",
                    eventName, inventoryTopic, headerCode, e.getMessage(), e);
        }
    }

}
