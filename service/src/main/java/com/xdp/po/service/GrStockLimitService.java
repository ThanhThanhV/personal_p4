package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.MessageContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.search.ItemWarehouseSearch;
import com.xdp.po.integration.MdItemExchangeService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.Objects;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.dto.response.StockLimitResult.Observation;
import com.xdp.po.repository.custom.StockLimitHistoryCustomRepo;
import com.xdp.po.integration.StockLimitClient;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.md.sdk.dto.SiteDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.po.model.GrHeader;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GrStockLimitService {
    private final StockLimitClient client;
    private final GrInvSyncConfigService syncConfig;
    private final GrHeaderRepo headerRepo;
    private final GrTransactionRepo transactionRepo;
    private final EntityReferenceResolver resolver;
    private final MdPoCatalog mdCatalog;
    private final StockLimitHistoryCustomRepo history;
    private final MdItemExchangeService exchanges;

    public void record(RequestContext context, Long documentId, String documentCode, String action,
                       StockLimitResult result) {
        if (result != null && !result.observations().isEmpty()) {
            record(context, List.of(documentId), documentCode, action, result);
        }
    }

    public void record(RequestContext context, List<Long> documentIds, String documentCode, String action,
                       StockLimitResult result) {
        if (result != null && !result.observations().isEmpty()) {
            history.append(context, documentIds, documentCode, action, result);
        }
    }

    public StockLimitResult check(RequestContext context, GrHeaderDTO header, List<GrTransactionDTO> lines,
                                   boolean enforce) {
        // Chế độ server đã chốt; manual không gọi Kho và không kiểm Max.
        if (!Boolean.TRUE.equals(header.getSyncAuto()) || !GrReceiptExpiryService.applies(header)
                || lines.isEmpty()) {
            return null;
        }
        StockLimitResult result = client.maximum(context, lines);
        result = new StockLimitResult(result.mode(), result.blocked(), result.violations().stream()
                .map(violation -> new StockLimitResult.Violation(violation.checkId(), violation.itemCode(),
                        violation.siteCode(), violation.warehouseCode(), violation.unit(), violation.onHand(),
                        violation.quantity(), violation.afterQuantity(), violation.threshold(), violation.limit(),
                        maximumMessage(violation.itemCode(), violation.warehouseCode(), violation.onHand(),
                                violation.afterQuantity(), violation.threshold())))
                .toList(), result.checkedAt(), result.observations());
        if (enforce) {
            result.requireAllowed();
        }
        header.setStockLimit(result);
        return result;
    }

    private static String maximumMessage(String itemCode, String warehouseCode, BigDecimal current,
                                         BigDecimal after, BigDecimal threshold) {
        return MessageContext.getMessage("stock_limit.maximum", new Object[] {itemCode, warehouseCode,
                displayQuantity(current), displayQuantity(after), displayQuantity(threshold)});
    }

    private static String displayQuantity(BigDecimal quantity) {
        // Chỉ làm tròn khi hiển thị; so ngưỡng và payload vẫn dùng số lượng chính xác.
        return quantity == null ? "" : quantity.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** Chỉ lấy cấu hình/tồn một lần ngoài vòng; Item luôn do caller đã nạp từ mdCatalog. */
    public Check prepare(RequestContext context, GrHeaderDTO header, Collection<GrTransactionDTO> lines) {
        return prepare(context, header, lines, Map.of());
    }

    public Check prepare(RequestContext context, GrHeaderDTO header, Collection<GrTransactionDTO> lines,
                         Map<Long, ItemDTO> knownItems) {
        if (!Boolean.TRUE.equals(header.getSyncAuto()) || !GrReceiptExpiryService.applies(header) || lines.isEmpty()) {
            return null;
        }
        Set<Long> siteIds = lines.stream().filter(line -> line.getSiteCode() == null)
                .map(GrTransactionDTO::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> warehouseIds = lines.stream().filter(line -> line.getWarehouseCode() == null)
                .map(GrTransactionDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SiteDTO> siteMap = siteIds.isEmpty() ? Map.of() : mdCatalog.sitesByIds(context, siteIds);
        Map<Long, WarehouseDTO> warehouseMap = warehouseIds.isEmpty() ? Map.of()
                : mdCatalog.warehousesByIds(context, warehouseIds);
        Set<String> codes = new HashSet<>();
        lines.forEach(line -> {
            ItemDTO item = knownItems.get(line.getItemId());
            if (item != null) line.setItemCode(item.getCode());
            if (line.getSiteCode() == null && siteMap.containsKey(line.getSiteId())) {
                line.setSiteCode(siteMap.get(line.getSiteId()).getCode());
            }
            if (line.getWarehouseCode() == null && warehouseMap.containsKey(line.getWarehouseId())) {
                line.setWarehouseCode(warehouseMap.get(line.getWarehouseId()).getCode());
            }
            if (line.getItemCode() != null) codes.add(line.getItemCode());
        });
        StockLimitResult.Snapshot snapshot = client.snapshot(context, ItemWarehouseSearch.builder()
                .itemCodes(codes).build());
        Check check = new Check(snapshot, context, exchanges);
        // Chuẩn bị đơn vị nhập để cộng tổng lượng về đơn vị gốc trước khi so Max.
        for (GrTransactionDTO line : lines) {
            if (line.getItemCode() != null && line.getUnit() != null) {
                check.units.computeIfAbsent(line.getItemCode(), code -> new HashSet<>()).add(line.getUnit());
            }
        }
        header.setStockLimit(check.result());
        return check;
    }

    /** Lưu một dòng vẫn kiểm tổng nhu cầu của cùng Item trên toàn phiếu, không nạp lại Item. */
    public void checkLine(RequestContext context, GrHeaderDTO header, GrTransactionDTO line,
                          GrTransactionDTO stored, ItemDTO item) {
        if (!Boolean.TRUE.equals(header.getSyncAuto()) || !GrReceiptExpiryService.applies(header)) return;
        List<GrTransactionDTO> lines = new ArrayList<>();
        if (header.getId() != null) {
            try (Stream<GrTransactionDTO> rows = transactionRepo.findByHeaderIds(context.getCompanyId(), Set.of(header.getId()))) {
                rows.filter(row -> Objects.equals(row.getItemId(), item.getId()))
                        .filter(row -> stored == null || !Objects.equals(row.getId(), stored.getId()))
                        .forEach(lines::add);
            }
        }
        lines.add(line);
        Check check = prepare(context, header, lines, Map.of(item.getId(), item));
        completeExchanges(context, check, List.of(item));
        for (GrTransactionDTO row : lines) check.maximum(row, item);
    }

    public void completeExchanges(RequestContext context, Check check, Collection<ItemDTO> items) {
        if (check == null) return;
        List<ItemDTO> missing = items.stream()
                .filter(item -> item.getExchanges() == null || item.getExchanges().isEmpty())
                .filter(item -> check.units.getOrDefault(item.getCode(), Set.of()).stream()
                        .anyMatch(unit -> !Objects.equals(unit, item.getUnit()))).toList();
        if (!missing.isEmpty()) mdCatalog.loadExchanges(context, missing);
    }

    public static final class Check {
        private final StockLimitResult result;
        private final Map<Bucket, List<BaseTransactionDTO>> stock;
        private final Map<Bucket, BigDecimal> quantities = new LinkedHashMap<>();
        private final Map<Bucket, BigDecimal> onHand = new LinkedHashMap<>();
        private final Map<Bucket, Integer> observationIndex = new LinkedHashMap<>();
        private final Map<Bucket, Integer> warningIndex = new LinkedHashMap<>();
        private final Set<Long> checkedIds = new HashSet<>();
        private final Set<GrTransactionDTO> checkedNew = Collections.newSetFromMap(new IdentityHashMap<>());
        private final Map<String, Set<String>> units;

        private final RequestContext context;
        private final MdItemExchangeService exchanges;

        public Check(StockLimitResult.Snapshot snapshot, RequestContext context, MdItemExchangeService exchanges) {
            this.context = context;
            this.exchanges = exchanges;
            result = new StockLimitResult(snapshot.mode(), false, new ArrayList<>());
            stock = snapshot.stock().stream().collect(Collectors.groupingBy(Check::bucket));
            units = snapshot.stock().stream().collect(Collectors.groupingBy(BaseTransactionDTO::getItemCode,
                    Collectors.mapping(BaseTransactionDTO::getUnit, Collectors.toSet())));
        }

        public StockLimitResult result() { return result; }

        public void maximum(GrTransactionDTO line, ItemDTO item) {
            if (item == null) {
                throw new BusinessException(ValidationCode.gr_transaction_not_found_item);
            }
            if (item.getMaxOnHand() == null || item.getMaxOnHand() < 0) return;
            Bucket bucket = bucket(line);
            // Dòng có thể đi qua business rồi validate expiry trước lưu; chỉ cộng một lần theo ID.
            if (line.getId() != null && line.getId() > 0) {
                if (!checkedIds.add(line.getId())) return;
            } else if (!checkedNew.add(line)) return;
            BigDecimal current = onHand.computeIfAbsent(bucket, key -> stock.getOrDefault(key, List.of()).stream()
                    .map(row -> convert(item, row.getUnit(), row.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add));
            if (line.getQuantity() == null || line.getQuantity().signum() <= 0) {
                throw new BusinessException("stock_limit.invalid_response");
            }
            BigDecimal quantity = quantities.merge(bucket, convert(item, line.getUnit(), line.getQuantity()), BigDecimal::add);
            BigDecimal after = current.add(quantity);
            BigDecimal threshold = BigDecimal.valueOf(item.getMaxOnHand());
            Observation observation = new Observation(item.getCode(), item.getUnit(), item.getMinOnHand(),
                    item.getMaxOnHand(), current, quantity, after, "MAX", after.compareTo(threshold) > 0);
            Integer observationPosition = observationIndex.get(bucket);
            if (observationPosition == null) {
                observationIndex.put(bucket, result.observations().size());
                result.observations().add(observation);
            } else result.observations().set(observationPosition, observation);
            if (after.compareTo(threshold) > 0) {
                String message = maximumMessage(item.getCode(), line.getWarehouseCode(), current, after, threshold);
                if ("BLOCK".equals(result.mode())) throw new BusinessException(message);
                StockLimitResult.Violation violation = new StockLimitResult.Violation(line.getCheckId(), item.getCode(),
                        line.getSiteCode(), line.getWarehouseCode(), item.getUnit(), current, quantity,
                        after, threshold, "MAX", message);
                Integer index = warningIndex.get(bucket);
                if (index == null) {
                    warningIndex.put(bucket, result.violations().size());
                    result.violations().add(violation);
                } else result.violations().set(index, violation);
            }
        }

        private BigDecimal convert(ItemDTO item, String unit, BigDecimal quantity) {
            if (quantity == null) throw new BusinessException("stock_limit.invalid_response");
            if (quantity.signum() == 0 || Objects.equals(unit, item.getUnit())) return quantity;
            BigDecimal converted = exchanges.convertQuantity(context, item.getCode(), unit, item.getUnit(), quantity.abs(), item);
            return quantity.signum() < 0 ? converted.negate() : converted;
        }

        private static Bucket bucket(BaseTransactionDTO line) {
            return new Bucket(line.getItemCode());
        }

        private record Bucket(String item) { }
    }

    @Transactional(readOnly = true)
    public StockLimitResult preview(RequestContext context, GrRequest request) {
        if (request == null || request.getHeader() == null || request.getItem() == null) {
            throw new BusinessException(ValidationCode.request_required);
        }
        GrHeaderDTO header = request.getHeader();
        if (header.getId() != null) {
            header = MapperUtils.copy(headerRepo.findByCompanyIdAndId(context.getCompanyId(), header.getId())
                    .orElseThrow(() -> new BusinessException(ValidationCode.request_invalid)), new GrHeaderDTO());
        }
        header.setSyncAuto(syncConfig.effective(context, null).syncAuto());
        if (!Boolean.TRUE.equals(header.getSyncAuto()) || !GrReceiptExpiryService.applies(header)) {
            return new StockLimitResult("WARN", false, List.of());
        }
        Map<Long, GrTransactionDTO> stored = new LinkedHashMap<>();
        if (header.getId() != null) {
            try (Stream<GrTransactionDTO> stream = transactionRepo.findByHeaderIds(
                    context.getCompanyId(), Set.of(header.getId()))) {
                stored = stream.collect(Collectors.toMap(GrTransactionDTO::getId, line -> line));
            }
        }
        List<GrTransactionDTO> lines = new ArrayList<>();
        Map<Long, GrTransactionDTO> merged = stored;
        request.getItem().getTransactions().forEach(line -> {
            if (line.getId() == null || line.getId() <= 0) {
                lines.add(line);
            } else {
                merged.put(line.getId(), line);
            }
        });
        if (request.getItem().getDeleteIds() != null) {
            request.getItem().getDeleteIds().forEach(merged::remove);
        }
        lines.addAll(merged.values());
        resolver.resolveGrTransactionsForSave(context, lines);
        StockLimitResult result = check(context, header, lines, false);
        return result == null ? new StockLimitResult("WARN", false, List.of()) : result;
    }
}
