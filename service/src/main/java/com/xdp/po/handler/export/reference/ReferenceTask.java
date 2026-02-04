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

    public CompletableFuture<T> future() {
        return future;
    }

    public T join() {
        try {
            T result = future.join();

            // VALIDATION
            if (expectation == ApplicationConstants.ReferenceExpectation.NON_EMPTY) {
                boolean invalid =
                        result == null ||
                                (result instanceof Map && ((Map<?, ?>) result).isEmpty()) ||
                                (result instanceof Collection && ((Collection<?>) result).isEmpty());

                if (invalid && type == ApplicationConstants.ReferenceType.CRITICAL) {
                    throw new BusinessException(
                            "1997",
                            "---> Missing CRITICAL reference: " + name
                    );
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

}