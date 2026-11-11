package com.xdp.po.service.support;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Xử lý quy đổi đơn vị tính thuần túy dựa trên cấu hình Item và quan hệ exchanges từ MD SDK.
 * Độc lập với cơ chế cache và không phụ thuộc UnitConverter cũ của Kho.
 */
public final class ItemExchangeConversionEngine {

    private ItemExchangeConversionEngine() {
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
        if (item == null || item.getExchanges() == null) {
            throw new BusinessException(
                    ApplicationConstants.ValidationCode.transaction_validate_not_found_quantity_exchange);
        }

        String source = normalizeUnit(fromUnit);
        String target = normalizeUnit(toUnit);
        if (source == null || target == null) {
            throw missingExchange();
        }
        if (source.equals(target)) {
            return quantity;
        }

        List<ItemExchangeDTO> exchanges = item.getExchanges().stream()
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
        validateWholeQuantity(
                quantity,
                Boolean.TRUE.equals(path.firstEdge().getWholeQuantityOnly()),
                Boolean.TRUE.equals(item.getSerialRequired()));

        BigDecimal converted = quantity.multiply(path.factor());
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
        if (item == null || item.getExchanges() == null) {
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

        List<ItemExchangeDTO> exchanges = item.getExchanges().stream()
                .filter(ItemExchangeConversionEngine::isUsable)
                .sorted(Comparator.comparing((ItemExchangeDTO exchange) -> normalizeUnit(exchange.getFromUnit()))
                        .thenComparing(exchange -> normalizeUnit(exchange.getToUnit()))
                        .thenComparing(ItemExchangeDTO::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();

        Map<String, BigDecimal> result = new LinkedHashMap<>();
        result.put(sourceUnit, quantity);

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
                result.put(target, quantity.multiply(path.factor()));
            } catch (Exception ignored) {
                // Thử đảo chiều nếu là quy đổi từ base unit hoặc quan hệ 1-1
                try {
                    ConversionPath reversePath = findShortestDirectedPath(
                            item.getCode() != null && !item.getCode().isBlank() ? item.getCode() : Objects.toString(item.getId(), null),
                            target,
                            sourceUnit,
                            exchanges);
                    if (reversePath.factor().compareTo(BigDecimal.ZERO) > 0) {
                        result.put(target, quantity.divide(reversePath.factor(), 6, java.math.RoundingMode.HALF_UP));
                    }
                } catch (Exception ignored2) {
                    // Không có đường quy đổi
                }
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
        Map<String, List<ItemExchangeDTO>> graph = exchanges.stream()
                .collect(Collectors.groupingBy(
                        exchange -> normalizeUnit(exchange.getFromUnit()),
                        LinkedHashMap::new,
                        Collectors.toList()));

        if (source.equals(target)) {
            ItemExchangeDTO identity = graph.getOrDefault(source, List.of()).stream()
                    .filter(exchange -> target.equals(normalizeUnit(exchange.getToUnit())))
                    .findFirst()
                    .orElse(null);
            return new ConversionPath(BigDecimal.ONE, identity == null ? List.of() : List.of(identity));
        }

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
            for (ItemExchangeDTO edge : graph.getOrDefault(state.unit(), List.of())) {
                String next = normalizeUnit(edge.getToUnit());
                if (state.visited().contains(next)) {
                    continue;
                }
                int nextDepth = state.edges().size() + 1;
                if (nextDepth > bestDepth.getOrDefault(next, Integer.MAX_VALUE)) {
                    continue;
                }
                BigDecimal factor = state.factor().multiply(edge.getRate());
                List<ItemExchangeDTO> pathEdges = new ArrayList<>(state.edges());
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

    private record PathState(
            String unit,
            BigDecimal factor,
            List<ItemExchangeDTO> edges,
            Set<String> visited
    ) {
    }

    private record ConversionPath(BigDecimal factor, List<ItemExchangeDTO> edges) {
        ItemExchangeDTO firstEdge() {
            return edges.isEmpty() ? null : edges.getFirst();
        }
    }
}
