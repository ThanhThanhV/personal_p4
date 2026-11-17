package com.xdp.po.service.support;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Xử lý quy đổi đơn vị tính thuần túy dựa trên cấu hình Item và quan hệ exchanges từ MD SDK.
 * Hỗ trợ đồ thị 2 chiều (tự động suy luận tỷ lệ đảo ngược), tìm đường đi ngắn nhất BFS
 * và độc lập hoàn toàn với UnitConverter cũ của Kho.
 */
public final class ItemExchangeConversionEngine {

    private static final int INTERNAL_SCALE = 12;

    private ItemExchangeConversionEngine() {
    }

    public static BigDecimal convert(
            String fromUnit,
            String toUnit,
            BigDecimal quantity,
            ItemDTO item
    ) {
        return convert(item == null ? null : item.getCode(), fromUnit, toUnit, quantity, item);
    }

    public static BigDecimal findConversionFactor(
            ItemDTO item,
            String fromUnit,
            String toUnit
    ) {
        return convert(item == null ? null : item.getCode(), fromUnit, toUnit, BigDecimal.ONE, item);
    }

    public static BigDecimal convert(
            Object itemReference,
            String fromUnit,
            String toUnit,
            BigDecimal quantity,
            ItemDTO item
    ) {
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.transaction_validate_quantity_not_positive);
        }

        String source = normalizeUnit(fromUnit);
        String target = normalizeUnit(toUnit);
        if (source == null || target == null) {
            throw missingExchange();
        }
        if (source.equals(target)) {
            return quantity;
        }

        if (item == null) {
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.transaction_validate_not_found_quantity_exchange);
        }

        List<ItemExchangeDTO> exchanges = item.getExchanges() == null ? List.of() : item.getExchanges().stream()
                .filter(ItemExchangeConversionEngine::isUsable)
                .sorted(Comparator.comparing((ItemExchangeDTO exchange) -> normalizeUnit(exchange.getFromUnit()))
                        .thenComparing(exchange -> normalizeUnit(exchange.getToUnit()))
                        .thenComparing(ItemExchangeDTO::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();

        if (Boolean.TRUE.equals(item.getSerialRequired()) && hasFraction(quantity)) {
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.serial_validate_invalid_quantity_integer);
        }

        ConversionPath path = findShortestDirectedPath(
                item.getCode() != null && !item.getCode().isBlank() ? item.getCode() : Objects.toString(itemReference, null),
                source, target, exchanges);
        ConversionEdge first = path.firstEdge();
        boolean wholeOnly = first != null && first.originalExchange() != null
                && Boolean.TRUE.equals(first.originalExchange().getWholeQuantityOnly());
        validateWholeQuantity(
                quantity,
                wholeOnly,
                Boolean.TRUE.equals(item.getSerialRequired()));

        BigDecimal converted = quantity.multiply(path.factor()).stripTrailingZeros();
        if (Boolean.TRUE.equals(item.getSerialRequired()) && hasFraction(converted)) {
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.serial_validate_invalid_quantity_integer);
        }
        return converted;
    }

    public static Map<String, BigDecimal> convertToAll(
            ItemDTO item,
            String requestedSourceUnit,
            BigDecimal quantity
    ) {
        return convertToAll(item, quantity, requestedSourceUnit);
    }

    public static Map<String, Double> convertToAll(
            ItemDTO item,
            String requestedSourceUnit,
            Double quantity
    ) {
        if (quantity == null) {
            return Map.of();
        }
        Map<String, BigDecimal> converted = convertToAll(item, BigDecimal.valueOf(quantity), requestedSourceUnit);
        Map<String, Double> result = new LinkedHashMap<>();
        converted.forEach((k, v) -> result.put(k, v != null ? v.doubleValue() : null));
        return result;
    }

    public static Map<String, BigDecimal> convertToAll(
            ItemDTO item,
            BigDecimal quantity,
            String requestedSourceUnit
    ) {
        if (item == null) {
            return Map.of();
        }
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            return Map.of();
        }
        String baseUnit = normalizeUnit(item.getUnit());
        String sourceUnit = requestedSourceUnit == null || requestedSourceUnit.isBlank()
                ? baseUnit : normalizeUnit(requestedSourceUnit);
        if (sourceUnit == null) {
            return Map.of();
        }

        Map<String, BigDecimal> result = new LinkedHashMap<>();
        result.put(sourceUnit, quantity);

        List<ItemExchangeDTO> exchanges = item.getExchanges() == null ? List.of() : item.getExchanges().stream()
                .filter(ItemExchangeConversionEngine::isUsable)
                .sorted(Comparator.comparing((ItemExchangeDTO exchange) -> normalizeUnit(exchange.getFromUnit()))
                        .thenComparing(exchange -> normalizeUnit(exchange.getToUnit()))
                        .thenComparing(ItemExchangeDTO::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();

        if (exchanges.isEmpty()) {
            return result;
        }

        Set<String> targets = exchanges.stream()
                .flatMap(exchange -> java.util.stream.Stream.of(
                        normalizeUnit(exchange.getFromUnit()),
                        normalizeUnit(exchange.getToUnit())))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        if (baseUnit != null) {
            targets.add(baseUnit);
        }

        for (String target : targets) {
            if (sourceUnit.equals(target)) {
                continue;
            }
            try {
                ConversionPath path = findShortestDirectedPath(
                        item.getCode() != null && !item.getCode().isBlank() ? item.getCode() : Objects.toString(item.getId(), null),
                        sourceUnit,
                        target,
                        exchanges);
                result.put(target, quantity.multiply(path.factor()).stripTrailingZeros());
            } catch (Exception ignored) {
                // Không có đường quy đổi tới target
            }
        }
        return result;
    }

    public static Map<String, BigDecimal> convertDirectFromBase(
            ItemDTO item,
            BigDecimal quantity
    ) {
        return convertToAll(item, quantity, item == null ? null : item.getUnit());
    }

    private static ConversionPath findShortestDirectedPath(
            Object itemReference,
            String source,
            String target,
            List<ItemExchangeDTO> exchanges
    ) {
        if (source.equals(target)) {
            return new ConversionPath(BigDecimal.ONE, List.of());
        }

        Map<String, List<ConversionEdge>> graph = buildGraph(exchanges);

        Deque<PathState> queue = new ArrayDeque<>();
        queue.add(new PathState(source, BigDecimal.ONE, List.of(), Set.of(source)));
        Map<String, Integer> bestDepth = new HashMap<>();
        bestDepth.put(source, 0);
        int targetDepth = Integer.MAX_VALUE;
        List<ConversionPath> candidates = new ArrayList<>();

        while (!queue.isEmpty()) {
            PathState state = queue.removeFirst();
            if (state.edges().size() >= targetDepth) {
                continue;
            }
            for (ConversionEdge edge : graph.getOrDefault(state.unit(), List.of())) {
                String next = edge.to();
                if (state.visited().contains(next)) {
                    continue;
                }
                int nextDepth = state.edges().size() + 1;
                if (nextDepth > bestDepth.getOrDefault(next, Integer.MAX_VALUE)) {
                    continue;
                }
                BigDecimal factor = state.factor().multiply(edge.rate());
                List<ConversionEdge> pathEdges = new ArrayList<>(state.edges());
                pathEdges.add(edge);
                if (next.equals(target)) {
                    targetDepth = nextDepth;
                    candidates.add(new ConversionPath(factor, List.copyOf(pathEdges)));
                    continue;
                }
                bestDepth.put(next, nextDepth);
                Set<String> visited = new HashSet<>(state.visited());
                visited.add(next);
                queue.addLast(new PathState(next, factor, List.copyOf(pathEdges), Set.copyOf(visited)));
            }
        }

        if (candidates.isEmpty()) {
            throw missingExchange();
        }
        return candidates.getFirst();
    }

    private static Map<String, List<ConversionEdge>> buildGraph(List<ItemExchangeDTO> exchanges) {
        Map<String, List<ConversionEdge>> graph = new LinkedHashMap<>();
        Set<String> explicitPairs = new HashSet<>();

        // 1. Thêm các cạnh xuôi tường minh
        for (ItemExchangeDTO exchange : exchanges) {
            String from = normalizeUnit(exchange.getFromUnit());
            String to = normalizeUnit(exchange.getToUnit());
            if (from != null && to != null && exchange.getRate() != null && exchange.getRate().compareTo(BigDecimal.ZERO) > 0) {
                graph.computeIfAbsent(from, k -> new ArrayList<>())
                        .add(new ConversionEdge(from, to, exchange.getRate(), exchange));
                explicitPairs.add(from + "->" + to);
            }
        }

        // 2. Tự động suy luận các cạnh đảo ngược nếu chưa có cấu hình tường minh
        for (ItemExchangeDTO exchange : exchanges) {
            String from = normalizeUnit(exchange.getFromUnit());
            String to = normalizeUnit(exchange.getToUnit());
            if (from != null && to != null && exchange.getRate() != null && exchange.getRate().compareTo(BigDecimal.ZERO) > 0) {
                if (!explicitPairs.contains(to + "->" + from)) {
                    BigDecimal inverseRate = BigDecimal.ONE.divide(exchange.getRate(), INTERNAL_SCALE, RoundingMode.HALF_UP);
                    graph.computeIfAbsent(to, k -> new ArrayList<>())
                            .add(new ConversionEdge(to, from, inverseRate, exchange));
                }
            }
        }
        return graph;
    }

    private static boolean isUsable(ItemExchangeDTO exchange) {
        return exchange != null
                && exchange.getFromUnit() != null
                && exchange.getToUnit() != null
                && exchange.getRate() != null
                && exchange.getRate().compareTo(BigDecimal.ZERO) > 0
                && (exchange.getStatus() == null || Objects.equals(exchange.getStatus(), ApplicationConstants.ENTITY_ACTIVE));
    }

    private static void validateWholeQuantity(
            BigDecimal quantity,
            boolean wholeQuantityOnly,
            boolean serialRequired
    ) {
        if (!hasFraction(quantity)) {
            return;
        }
        if (serialRequired) {
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.serial_validate_invalid_quantity_integer);
        }
        if (wholeQuantityOnly) {
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.item_exchange_whole_quantity_required,
                    quantity.toPlainString());
        }
    }

    private static boolean hasFraction(BigDecimal quantity) {
        return quantity.stripTrailingZeros().scale() > 0;
    }

    public static String normalizeUnit(String unit) {
        return unit == null ? null : unit.trim().toUpperCase(Locale.ROOT);
    }

    private static BusinessException missingExchange() {
        return new BusinessException(
                ApplicationConstants.ValidationCode.transaction_validate_not_found_quantity_exchange);
    }

    private record ConversionEdge(String from, String to, BigDecimal rate, ItemExchangeDTO originalExchange) {
    }

    private record PathState(
            String unit,
            BigDecimal factor,
            List<ConversionEdge> edges,
            Set<String> visited
    ) {
    }

    private record ConversionPath(BigDecimal factor, List<ConversionEdge> edges) {
        ConversionEdge firstEdge() {
            return edges.isEmpty() ? null : edges.getFirst();
        }
    }
}
