package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.MessageContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.search.ItemWarehouseSearch;
import com.xdp.po.service.support.ItemExchangeConversionEngine;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MapperUtils;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.request.GrRequest;
import com.xdp.po.dto.response.StockLimitResult;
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

    public StockLimitResult check(RequestContext context, GrHeaderDTO header, List<GrTransactionDTO> lines,
                                   boolean enforce) {
        // Chế độ server đã chốt; manual không gọi Kho và không kiểm Max.
        if (!Boolean.TRUE.equals(header.getSyncAuto()) || !GrReceiptExpiryService.applies(header)
                || lines.isEmpty()) {
            return null;
        }
        StockLimitResult result = client.maximum(context, lines);
        if (enforce) {
            result.requireAllowed();
        }
        header.setStockLimit(result);
        return result;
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
        Set<String> sites = new HashSet<>();
        Set<String> warehouses = new HashSet<>();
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
            if (line.getSiteCode() != null) sites.add(line.getSiteCode());
            if (line.getWarehouseCode() != null) warehouses.add(line.getWarehouseCode());
        });
        StockLimitResult.Snapshot snapshot = client.snapshot(context, ItemWarehouseSearch.builder()
                .itemCodes(codes).siteCodes(sites).warehouseCodes(warehouses).build());
        Check check = new Check(snapshot);
        // Lượng nhập chỉ dùng cho thông tin cảnh báo nhưng vẫn cần quy đổi trước vòng, kể cả khi tồn đã ở đơn vị gốc.
        for (GrTransactionDTO line : lines) {
            if (line.getItemCode() != null && line.getUnit() != null) {
                check.units.computeIfAbsent(line.getItemCode(), code -> new HashSet<>()).add(line.getUnit());
            }
        }
        header.setStockLimit(check.result());
        return check;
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
        private final Set<Bucket> checked = new HashSet<>();
        private final Map<String, Set<String>> units;

        public Check(StockLimitResult.Snapshot snapshot) {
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
            if (checked.contains(bucket)) return;
            BigDecimal onHand = stock.getOrDefault(bucket, List.of()).stream()
                    .map(row -> convert(item, row.getUnit(), row.getQuantity())).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal threshold = BigDecimal.valueOf(item.getMaxOnHand());
            if (onHand.compareTo(threshold) >= 0) {
                String message = MessageContext.getMessage("stock_limit.maximum", new Object[] {item.getCode(),
                        line.getWarehouseCode(), onHand.toPlainString(), onHand.toPlainString(), threshold.toPlainString()});
                if ("BLOCK".equals(result.mode())) throw new BusinessException(message);
                BigDecimal quantity = line.getQuantity() == null ? BigDecimal.ZERO
                        : convert(item, line.getUnit(), line.getQuantity());
                result.violations().add(new StockLimitResult.Violation(line.getCheckId(), item.getCode(),
                        line.getSiteCode(), line.getWarehouseCode(), item.getUnit(), onHand, quantity,
                        onHand.add(quantity), threshold, "MAX", message));
            }
            checked.add(bucket);
        }

        private static BigDecimal convert(ItemDTO item, String unit, BigDecimal quantity) {
            if (quantity == null) throw new BusinessException("stock_limit.invalid_response");
            if (quantity.signum() == 0 || Objects.equals(unit, item.getUnit())) return quantity;
            BigDecimal converted = ItemExchangeConversionEngine.convert(unit, item.getUnit(), quantity.abs(), item);
            return quantity.signum() < 0 ? converted.negate() : converted;
        }

        private static Bucket bucket(BaseTransactionDTO line) {
            return new Bucket(line.getItemCode(), line.getSiteCode(), line.getWarehouseCode());
        }

        private record Bucket(String item, String site, String warehouse) { }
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
