package com.xdp.po.handler.export.reference;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.utils.ApplicationConstants;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

@Slf4j
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ReferenceTask<T> {

    String name;
    ApplicationConstants.ReferenceType type;
    ApplicationConstants.ReferenceExpectation expectation;
    CompletableFuture<T> future;

    public ReferenceTask(
            String name,
            ApplicationConstants.ReferenceType type,
            ApplicationConstants.ReferenceExpectation expectation,
            CompletableFuture<T> future
    ) {
        this.name = name;
        this.type = type;
        this.expectation = expectation;
        this.future = future;
    }

    public CompletableFuture<T> future() {
        return future;
    }

    public T join() {
        try {
            T result = future.join();

            if (type == ApplicationConstants.ReferenceType.CRITICAL
                    && expectation == ApplicationConstants.ReferenceExpectation.NON_EMPTY
                    && isEmpty(result)) {
                throw new BusinessException("1997", "---> Missing CRITICAL reference: " + name);
            }

            return result;
        } catch (CompletionException e) {
            if (type == ApplicationConstants.ReferenceType.CRITICAL) {
                throw new BusinessException("1997", "---> Failed to load CRITICAL reference: " + name, e.getCause());
            }
            return null;
        }
    }

    public void validateOptional() {
        if (expectation == ApplicationConstants.ReferenceExpectation.NON_EMPTY
                && isEmpty(future.join())) {
            log.warn(
                    "[REFERENCE][OPTIONAL][EMPTY] {} returned empty",
                    name
            );
        }
    }

    private boolean isEmpty(Object data) {
        if (data == null) return true;
        if (data instanceof Map<?, ?> m) return m.isEmpty();
        if (data instanceof Collection<?> c) return c.isEmpty();
        return false;
    }

}