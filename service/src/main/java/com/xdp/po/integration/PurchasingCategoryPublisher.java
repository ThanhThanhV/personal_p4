package com.xdp.po.integration;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.MapUtils;
import com.xdp.po.model.DeliveryTerms;
import com.xdp.po.model.PurType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class PurchasingCategoryPublisher {

    private final EventPublish eventPublish;

    public void publish(RequestContext context, PurType row) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("type", row.getType());
        properties.put("duration", row.getDuration());
        properties.put("transType", row.getTransType());
        properties.put("itemType", row.getItemType());
        publish(context, row, "pur-type", properties);
    }

    public void publish(RequestContext context, DeliveryTerms row) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("deliveryTermType", row.getType());
        publish(context, row, "pur-delivery", properties);
    }

    private void publish(RequestContext context, Object row, String type, Map<String, Object> properties) {
        Map<String, Object> data = new LinkedHashMap<>(MapUtils.toMap(row));
        data.put("type", type);
        data.put("attrs", properties);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("entity", "scm-category");
        payload.put("scm-category", data);
        payload.put("sourceApplication", "scm-po-service");
        payload.put("action", "update");
        payload.put("uid", context.getRequester());
        enqueue(context, payload);
    }

    public void publishEntity(RequestContext context, String entity, Object row, String action) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("entity", entity);
        payload.put(entity, MapUtils.toMap(row));
        payload.put("action", action);
        payload.put("uid", context.getRequester());
        enqueue(context, payload);
    }

    private void enqueue(RequestContext context, Map<String, Object> payload) {
        EventRequest<Map<String, Object>> request = new EventRequest<>();
        request.setCompanyId(context.getCompanyId());
        request.setEvent("sync-entity");
        request.setPayload(payload);
        // Dùng topic MD hiện hữu và chỉ phát khi bảng PO đã commit thành công.
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Purchasing catalog publication requires a transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                eventPublish.publish("md-service", context.getCompanyId(), request);
            }
        });
    }
}
