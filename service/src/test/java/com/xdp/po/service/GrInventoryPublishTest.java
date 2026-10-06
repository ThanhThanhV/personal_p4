package com.xdp.po.service;

import com.xdp.kafka.service.EventPublish;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.integration.InventoryProcess;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GrInventoryPublishTest {
    @Test
    void eventChiPublishSauCommitVaKhongPublishKhiRollback() {
        EventPublish publisher = mock(EventPublish.class);
        InventoryProcess process = new InventoryProcess();
        ReflectionTestUtils.setField(process, "eventPublish", publisher);
        ReflectionTestUtils.setField(process, "inventoryTopic", "inventory-test");
        TransactionSynchronizationManager.initSynchronization();
        try {
            process.syncInventory(RequestContext.of(137L, "test"),
                    GrHeaderDTO.builder().code("GR-1").syncAuto(false).build(), List.of());
            verifyNoInteractions(publisher);
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            verify(publisher).publish(eq("inventory-test"), eq(137L), any());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        reset(publisher);
        TransactionSynchronizationManager.initSynchronization();
        try {
            process.syncInventory(RequestContext.of(137L, "test"),
                    GrHeaderDTO.builder().code("GR-1").build(), List.of());
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            verifyNoInteractions(publisher);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
