package com.xdp.po.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.utils.Constants;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class MapUtils extends com.xdp.lib.utils.MapUtils {

    private static final Pattern CAMEL_CASE_PATTERN = Pattern.compile("(?=\\p{Upper})");

    @SuppressWarnings("unchecked")
    public static String getLatestResponsibleId(Map<String, Object> data) {
        if (data == null) return null;

        Object activitiesObj = data.get("activities");
        if (!(activitiesObj instanceof List)) return null;

        List<Map<String, Object>> activities =
                (List<Map<String, Object>>) activitiesObj;

        if (activities.isEmpty()) return null;

        Object tasksObj = activities.getFirst().get("tasks");
        if (!(tasksObj instanceof List)) return null;

        List<Map<String, Object>> tasks =
                (List<Map<String, Object>>) tasksObj;

        return tasks.stream()
                .filter(t -> t.get("closeOn") instanceof Number)
                .max(Comparator.comparing(
                        t -> ((Number) t.get("closeOn")).longValue()
                ))
                .map(t -> (String) t.get("responsibleId"))
                .orElse(null);
    }

    public static String getLatestApproved(Map<String, Object> data) {
        try {

            if (data == null) return null;

            Object activitiesObj = data.get("activities");
            if (!(activitiesObj instanceof List)) return null;

            List<?> activities = (List<?>) activitiesObj;

            return activities.stream()
                    // Lọc các phần tử là Map trong danh sách activities
                    .filter(act -> act instanceof Map)
                    .map(act -> ((Map<?, ?>) act).get("tasks"))
                    // Lọc các mảng tasks hợp lệ
                    .filter(tasksObj -> tasksObj instanceof List)
                    .flatMap(tasksObj -> ((List<?>) tasksObj).stream())
                    // Lọc các task hợp lệ có createDate
                    .filter(task -> task instanceof Map)
                    .map(task -> (Map<?, ?>) task)
                    .filter(task -> task.get("createDate") != null)
                    // Lấy task có createDate LỚN NHẤT (người phê duyệt cuối cùng)
                    .max(Comparator.comparing(task -> String.valueOf(task.get("createDate"))))
                    // Lấy ra responsibleId
                    .map(task -> Objects.toString(task.get("responsibleId"), null))
                    .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    public static Map<String, Object> processMapperData(
            Map<String, Object> data
    ) {
        Map<String, Object> result = new HashMap<>();

        data.forEach((key, value) -> {
            String column = CAMEL_CASE_PATTERN
                    .splitAsStream(key)
                    .map(String::toLowerCase)
                    .collect(Collectors.joining("_"));

            result.put(column, value);
        });

        return result;
    }

    public static Map<String, Object> mergeData(
            Map<String, Object> existingData,
            Map<String, Object> newData
    ) {
        Map<String, Object> result = ObjectUtils.isEmpty(existingData)
                ? new HashMap<>()
                : new HashMap<>(existingData);

        if (ObjectUtils.isEmpty(newData)) {
            return result;
        }

        for (Map.Entry<String, Object> entry : newData.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            Object oldValue = result.get(key);

            if (!Objects.equals(oldValue, value)) {
                result.put(key, value);
            }
        }

        return result;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> getMap(Map<String, Object> map, String key) {
        if (ObjectUtils.isEmpty(map) || ObjectUtils.isEmpty(key)) {
            return new HashMap<>();
        }

        Object value = map.get(key);

        if (value instanceof Map<?, ?> rawMap) {
            return new HashMap<>((Map<String, Object>) rawMap);
        }

        return new HashMap<>();
    }

    public static Map<String, Object> putNestedMap(
            Map<String, Object> data,
            String key,
            Map<String, Object> nestedValue
    ) {
        Map<String, Object> safeData = ObjectUtils.isEmpty(data)
                ? new HashMap<>()
                : new HashMap<>(data);

        safeData.put(key, nestedValue);

        return safeData;
    }

    public static BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof BigDecimal bd) {
            return bd;
        }

        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }

        String str = value.toString();

        if (str.isBlank()) {
            return null;
        }

        return new BigDecimal(str);
    }

    public static String getString(Map<String, Object> map, String key) {
        if (ObjectUtils.isEmpty(map) || ObjectUtils.isEmpty(key)) {
            return null;
        }

        Object value = map.get(key);
        return value == null ? null : value.toString();
    }

    public static BigDecimal getBigDecimal(Map<String, Object> map, String key) {
        if (ObjectUtils.isEmpty(map) || ObjectUtils.isEmpty(key)) {
            return null;
        }

        return toBigDecimal(map.get(key));
    }

    public static BigDecimal safe(BigDecimal d) {
        return d == null ? BigDecimal.ZERO : d;
    }

    public static List<Map<String, Object>> getListMap(Map<String, Object> map, String key) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (map != null) {
            if (map.containsKey(key)) {
                Object value = map.get(key);
                if (value instanceof List) {
                    return (List<Map<String, Object>>) value;
                }
            }
        }
        return result;
    }

    public static String replace(Map<String, Object> mapper, String temp) {
        StringBuilder buffer = new StringBuilder();
        if (temp != null && !temp.isEmpty()) {
            Matcher matcher = Constants.PATTERN_URI.matcher(temp);
            int count = 0;
            while (matcher.find()) {
                String name = matcher.group("name");
                if (mapper != null && mapper.containsKey(name)) {
                    Object value = mapper.get(name);
                    if (value == null) {
                        value = "";
                    }
                    matcher.appendReplacement(buffer, value.toString());
                } else {
                    matcher.appendReplacement(buffer, "N/A");
                }
                count++;
                if (count > 1000) {
                    break;
                }
            }
            matcher.appendTail(buffer);
        }
        return buffer.toString();
    }

    public static Map<String, Object> convertStringToMap(String str) {
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            return objectMapper.readValue(str, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new HashMap<>();
    }

    public static Map<String, Object> toMap(Object obj) {
        return new ObjectMapper().convertValue(obj, new TypeReference<Map<String, Object>>() {
        });
    }

}
