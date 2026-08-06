package com.xdp.po.service.support;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NullSafeCollectionsTest {

    @Test
    void convertsNullMapsAndListsToEmptyCollections() {
        Map<String, Object> map = NullSafeCollections.emptyIfNull((Map<String, Object>) null);
        List<Object> list = NullSafeCollections.emptyIfNull((List<Object>) null);

        assertThat(map).isEmpty();
        assertThat(list).isEmpty();
    }

    @Test
    void preservesNonNullResponses() {
        Map<String, Integer> map = Map.of("key", 1);
        List<Integer> list = List.of(1);

        assertThat(NullSafeCollections.emptyIfNull(map)).isSameAs(map);
        assertThat(NullSafeCollections.emptyIfNull(list)).isSameAs(list);
    }
}
