package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RedisLockServiceTest {
    final RedissonClient client = mock(RedissonClient.class);
    final RLock lock = mock(RLock.class);
    final RedisLockService service = new RedisLockService(client);

    void setup(boolean acquired) throws InterruptedException {
        when(client.getLock("lock:company_id:137:gr_inventory:GR-1")).thenReturn(lock);
        when(lock.tryLock(5, TimeUnit.SECONDS)).thenReturn(acquired);
        when(lock.isHeldByCurrentThread()).thenReturn(acquired);
    }

    @Test
    void watchdogLockDoesNotUseFixedLeaseAndReleasesAfterWork() throws Exception {
        setup(true);
        assertEquals("done", service.executeInventoryProgress(137L, "GR-1", () -> "done"));
        verify(lock).tryLock(5, TimeUnit.SECONDS);
        verify(lock, never()).tryLock(anyLong(), anyLong(), any());
        verify(lock).unlock();
    }

    @Test
    void lockContentionNeverRunsTheAction() throws Exception {
        setup(false);
        AtomicInteger count = new AtomicInteger();
        assertThrows(BusinessException.class,
                () -> service.executeInventoryProgress(137L, "GR-1", count::incrementAndGet));
        assertEquals(0, count.get());
        verify(lock, never()).unlock();
    }

    @Test
    void failedActionIsNotRetriedAndStillUnlocks() throws Exception {
        setup(true);
        AtomicInteger count = new AtomicInteger();
        assertThrows(IllegalStateException.class, () -> service.executeInventoryProgress(137L, "GR-1", () -> {
            count.incrementAndGet();
            throw new IllegalStateException("FM failed");
        }));
        assertEquals(1, count.get());
        verify(lock).unlock();
    }

    @Test
    void unlockFailureDoesNotTurnCommittedWorkIntoAnError() throws Exception {
        setup(true);
        doThrow(new IllegalStateException("Redis disconnected")).when(lock).unlock();
        assertEquals("done", service.executeInventoryProgress(137L, "GR-1", () -> "done"));
    }
}
