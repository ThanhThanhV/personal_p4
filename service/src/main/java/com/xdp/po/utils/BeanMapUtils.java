package com.xdp.po.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.Map;

public final class BeanMapUtils {

    private static final ObjectMapper SNAKE_MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

    private BeanMapUtils() {
    }

    public static Map<String, Object> toSnakeCaseMap(Object source) {
        if (source == null) return Map.of();
        return SNAKE_MAPPER.convertValue(
                source,
                new TypeReference<>() {
                }
        );
    }

}
