package com.xdp.po.handler.export.reference;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.utils.ApplicationConstants;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public class ReferenceTask<T> {

    private final String name;
    private final ApplicationConstants.ReferenceType type;
    private final ApplicationConstants.ReferenceExpectation expectation;
    private final CompletableFuture<T> future;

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

    public T join() {
        try {
            T result = future.join();

            // NON_EMPTY check
            if (expectation == ApplicationConstants.ReferenceExpectation.NON_EMPTY) {
                if (isEmpty(result)) {
                    throw new BusinessException("1997", "---> Missing required reference data: " + name);
                }
            }

            return result;
        } catch (CompletionException e) {
            if (type == ApplicationConstants.ReferenceType.CRITICAL) {
                throw new BusinessException(
                        "1997",
                        "---> Failed to load CRITICAL reference: " + name,
                        e.getCause()
                );
            }
            return null;
        }
    }

    private boolean isEmpty(Object result) {
        if (result == null) return true;
        if (result instanceof Map) return ((Map<?, ?>) result).isEmpty();
        if (result instanceof Collection) return ((Collection<?>) result).isEmpty();
        return false;
    }

    public CompletableFuture<T> future() {
        return future;
    }

}
