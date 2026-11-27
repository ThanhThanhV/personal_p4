package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class RedisLockService {

    final RedissonClient redissonClient;

    static final long WAIT_TIME = 5;
    static final long LEASE_TIME = 30;

    public static class LockKeyBuilder {
        public static String giReturnHeader(Long cid, String grHeaderCode) {
            return String.format("lock:company_id:%d:gi_return:gr_header_code:%s", cid, grHeaderCode);
        }
    }

    /**
     * Khóa tác vụ theo GR, watchdog gia hạn khi HTTP kéo dài; không giữ connection/khóa DB.
     */
    public <T> T executeInventoryProgress(Long companyId, String code, Supplier<T> action) {
        String key = String.format("lock:company_id:%d:gr_inventory:%s", companyId, code);
        RLock lock = redissonClient.getLock(key);
        boolean acquired = false;
        try {
            acquired = lock.tryLock(WAIT_TIME, TimeUnit.SECONDS);
            if (!acquired) {
                throw new BusinessException(ValidationCode.redis_lock_not_acquired, key);
            }
            return action.get();
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ValidationCode.redis_lock_interrupted);
        } finally {
            try {
                if (acquired && lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            } catch (RuntimeException failure) {
                log.error("GR inventory unlock failed: {}", key, failure);
            }
        }
    }

    public <T> T executeMultiLock(List<String> keys, Supplier<T> action, int retryTimes, long waitMillis) {
        int attempt = 0;
        while (true) {
            List<RLock> locks = new ArrayList<>();
            boolean actionStarted = false;
            try {
                for (String key : keys.stream().distinct().sorted().toList()) {
                    RLock lock = redissonClient.getLock(key);
                    if (!lock.tryLock(WAIT_TIME, LEASE_TIME, TimeUnit.SECONDS)) {
                        throw new BusinessException(ValidationCode.redis_lock_not_acquired, key);
                    }
                    locks.add(lock);
                }
                actionStarted = true;
                return action.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new BusinessException(ValidationCode.redis_lock_interrupted);
            } catch (Exception e) {
                if (actionStarted && e instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                attempt++;
                if (attempt > retryTimes) {
                    throw new BusinessException(ValidationCode.redis_lock_retry_exhausted,
                            String.valueOf(retryTimes));
                }
                try {
                    Thread.sleep(waitMillis);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    throw new BusinessException(ValidationCode.redis_lock_interrupted);
                }
            } finally {
                Collections.reverse(locks);
                for (RLock lock : locks) {
                    try {
                        if (lock.isHeldByCurrentThread()) {
                            lock.unlock();
                        }
                    } catch (Exception e) {
                        log.error("Redis unlock error", e);
                    }
                }
            }
        }
    }
}
