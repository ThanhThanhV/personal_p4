package com.xdp.po.service.support;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Normalizes nullable collection responses from shared/remote APIs. */
public final class NullSafeCollections {
    private NullSafeCollections() {
    }

    public static <K, V> Map<K, V> emptyIfNull(Map<K, V> value) {
        return value == null ? Collections.emptyMap() : value;
    }

    public static <T> List<T> emptyIfNull(List<T> value) {
        return value == null ? Collections.emptyList() : value;
    }
}
