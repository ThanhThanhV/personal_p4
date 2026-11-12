package com.xdp.po.integration;

import com.xdp.kafka.dto.EventRequest;
import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.model.PurType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class PurchasingCategoryPublisherTest {

    @Test
    @SuppressWarnings("unchecked")
    void publishesExistingMdEnvelopeOnlyAfterCommitAndKeepsZeroDuration() {
        EventPublish transport = mock(EventPublish.class);
        PurchasingCategoryPublisher publisher = new PurchasingCategoryPublisher(transport);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.initSynchronization();
        try {
            publisher.publish(RequestContext.of(137L, "tester"), PurType.builder()
                    .id(42L).companyId(137L).code("PO1").type("centralized").duration(0L).status(0).build());
            verifyNoInteractions(transport);
            TransactionSynchronization callback = TransactionSynchronizationManager.getSynchronizations().getFirst();
            callback.afterCommit();
            ArgumentCaptor<EventRequest<Map<String, Object>>> request = ArgumentCaptor.forClass(EventRequest.class);
            verify(transport).publish(eq("md-service"), eq(137L), request.capture());
            assertThat(request.getValue().getPayload()).containsEntry("entity", "scm-category")
                    .containsEntry("sourceApplication", "scm-po-service");
            Map<String, Object> category = (Map<String, Object>) request.getValue().getPayload().get("scm-category");
            assertThat(category).containsEntry("type", "pur-type").containsEntry("status", 0);
            assertThat((Map<String, Object>) category.get("attrs"))
                    .containsEntry("type", "centralized").containsEntry("duration", 0L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }
}
