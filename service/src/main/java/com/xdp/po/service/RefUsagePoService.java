package com.xdp.po.service;

import com.xdp.po.dto.TraceRefRequest;
import com.xdp.po.dto.TraceRefResponse;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.GrInventoryProgressDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrTransaction;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.service.support.ItemExchangeConversionEngine;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ApplicationConstants.BusinessType;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_po.sdk.dto.PoGrInvUsageDTO;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import com.xdp.scm_po.sdk.dto.projection.PoGrInvUsageProjection;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.EPSILON;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class RefUsagePoService {

    private final com.xdp.po.integration.InvRefClient invRefClient;

    final RefUsageRepo refUsageRepo;
    final PrTransactionRepo prTransactionRepo;
    final PoTransactionRepo poTransactionRepo;
    final GrTransactionRepo grTransactionRepo;

    final MdPoCatalog mdCatalog;
    final EntityReferenceResolver entityReferenceResolver;

    private static final String INVENTORY_GR_TYPE = com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType.INV_GR.getValue();
    private static final int REFERENCE_QUANTITY_SCALE = 6;

    public void enrichPoHeaders(RequestContext context, List<com.xdp.po.dto.PoHeaderDTO> headers) {
        Map<String, List<com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO>> progress = referenceQuantities(context,
                BusinessType.PO.getValue(), headers.stream().map(com.xdp.po.dto.PoHeaderDTO::getCode).collect(Collectors.toSet()));
        headers.forEach(h -> h.setReferenceQuantities(progress.getOrDefault(h.getCode(), List.of())));
    }

    public void enrichGrHeaders(RequestContext context, List<com.xdp.po.dto.GrHeaderDTO> headers) {
        Map<String, List<com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO>> progress = referenceQuantities(context,
                BusinessType.GR.getValue(), headers.stream().map(com.xdp.po.dto.GrHeaderDTO::getCode).collect(Collectors.toSet()));
        headers.forEach(h -> h.setReferenceQuantities(progress.getOrDefault(h.getCode(), List.of())));
    }

    public void enrichPoTransactions(RequestContext context, List<PoTransactionDTO> transactions,
                                      Map<String, ItemDTO> itemsByCode) {
        enrichTransactions(context, transactions, itemsByCode, BusinessType.PO.getValue(),
                PoTransactionDTO::setReferenceQuantity);
    }

    public void enrichGrTransactions(RequestContext context, List<GrTransactionDTO> transactions,
                                      Map<String, ItemDTO> itemsByCode) {
        enrichTransactions(context, transactions, itemsByCode, BusinessType.GR.getValue(),
                GrTransactionDTO::setReferenceQuantity);
    }

    /** Số thực nhập chỉ dùng Kho APPROVED; giữ referenceQuantity/usage nguyên nghĩa gửi duyệt. */
    public void enrichApprovedInventoryQuantities(RequestContext context, List<GrTransactionDTO> transactions,
            Map<String, ItemDTO> itemsByCode, Set<String> approvedCodes) {
        if (approvedCodes.isEmpty()) {
            return;
        }
        Map<SourceKey, GrTransactionDTO> sources = new HashMap<>();
        for (GrTransactionDTO line : transactions) {
            if (approvedCodes.contains(line.getHeaderCode())) {
                sources.put(new SourceKey(BusinessType.GR.getValue(), line.getHeaderCode(), line.getId()), line);
            }
        }
        Map<String, List<GrInventoryProgressDTO.Line>> snapshot =
                invRefClient.approvedInventoryQuantities(context, approvedCodes);
        Map<SourceKey, BigDecimal> receivedBase = new HashMap<>();
        Map<Long, ItemDTO> itemsById = mapItemsById(itemsByCode);
        Map<Long, Map<String, BigDecimal>> rates = new HashMap<>();
        snapshot.forEach((code, quantities) -> {
            for (GrInventoryProgressDTO.Line quantity : quantities) {
                SourceKey key = new SourceKey(BusinessType.GR.getValue(), code, quantity.sourceTransId());
                GrTransactionDTO source = sources.get(key);
                // Snapshot chứa cả dòng ngoài trang hiện tại; chỉ enrich các dòng đang trả về.
                if (source == null) {
                    continue;
                }
                if (!ApplicationConstants.STATUS_APPROVED.equals(quantity.status()) || quantity.quantity() == null
                        || quantity.quantity().signum() < 0) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
                }
                ItemDTO item = itemsById.get(source.getItemId());
                if (item == null) {
                    item = itemsByCode.get(source.getItemCode());
                }
                BigDecimal base = quantity.quantity().multiply(inventoryUnitRate(item, quantity.unit(), rates));
                receivedBase.merge(key, base, BigDecimal::add);
            }
        });
        for (GrTransactionDTO line : transactions) {
            if (!approvedCodes.contains(line.getHeaderCode())) {
                continue;
            }
            SourceKey key = new SourceKey(BusinessType.GR.getValue(), line.getHeaderCode(), line.getId());
            BigDecimal base = receivedBase.getOrDefault(key, BigDecimal.ZERO);
            if (base.signum() == 0) {
                line.setApprovedInvQuantity(BigDecimal.ZERO);
                continue;
            }
            ItemDTO item = itemsById.get(line.getItemId());
            if (item == null) {
                item = itemsByCode.get(line.getItemCode());
            }
            line.setApprovedInvQuantity(base.divide(inventoryUnitRate(item, line.getUnit(), rates),
                    8, RoundingMode.HALF_UP));
        }
    }

    private BigDecimal inventoryUnitRate(ItemDTO item, String unit, Map<Long, Map<String, BigDecimal>> rates) {
        if (item == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item);
        }
        String normalized = normalizeReferenceUnit(unit);
        if (normalized == null) {
            throw missingItemExchange(item, unit, item.getUnit());
        }
        return rates.computeIfAbsent(item.getId(), ignored -> new HashMap<>()).computeIfAbsent(normalized,
                ignored -> convertToBaseQuantity(item, normalized, BigDecimal.ONE, item.getUnit()));
    }

    public void enrichPrTransactions(RequestContext context, List<PrTransactionDTO> transactions,
                                     Map<String, ItemDTO> itemsByCode) {
        if (ObjectUtils.isEmpty(transactions)) {
            return;
        }

        Set<Long> prTransIds = transactions.stream()
                .map(PrTransactionDTO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (prTransIds.isEmpty()) {
            return;
        }

        List<PoTransaction> poList = poTransactionRepo.findActiveByPrTransactionIds(context.getCompanyId(), prTransIds);

        Map<Long, List<PoTransaction>> poByPrId = new HashMap<>();
        Set<Long> poTransIds = new HashSet<>();
        Set<String> poCodes = new HashSet<>();
        for (PoTransaction pot : poList) {
            if (pot.getRefId() != null) poByPrId.computeIfAbsent(pot.getRefId(), k -> new ArrayList<>()).add(pot);
            if (pot.getId() != null) poTransIds.add(pot.getId());
            if (pot.getHeaderCode() != null) poCodes.add(pot.getHeaderCode());
        }

        Map<Long, List<RefUsage>> grUsageByPoId = poCodes.isEmpty() ? Map.of() :
                refUsageRepo.findInventoryUsage(context.getCompanyId(), BusinessType.PO.getValue(), poCodes, ApplicationConstants.ENTITY_ACTIVE).stream()
                        .filter(u -> BusinessType.GR.getValue().equals(u.getTargetType()) && u.getSourceTransId() != null)
                        .collect(Collectors.groupingBy(RefUsage::getSourceTransId));

        Map<Long, List<GrTransaction>> directGrByPoId = poTransIds.isEmpty() ? Map.of() :
                grTransactionRepo.findApprovedByPoTransactionIds(context.getCompanyId(), poTransIds).stream()
                        .filter(g -> g.getRefId() != null)
                        .collect(Collectors.groupingBy(GrTransaction::getRefId));

        Map<Long, ItemDTO> itemsById = mapItemsById(itemsByCode);
        for (PrTransactionDTO tx : transactions) {
            enrichSinglePrTransaction(tx, poByPrId.get(tx.getId()), grUsageByPoId, directGrByPoId, itemsByCode, itemsById);
        }
    }

    private void enrichSinglePrTransaction(
            PrTransactionDTO tx, List<PoTransaction> prPoLines,
            Map<Long, List<RefUsage>> grUsageByPoId, Map<Long, List<GrTransaction>> directGrByPoId,
            Map<String, ItemDTO> itemsByCode, Map<Long, ItemDTO> itemsById) {

        ItemDTO item = tx.getItemId() != null ? itemsById.get(tx.getItemId())
                : (itemsByCode != null ? itemsByCode.get(tx.getItemCode()) : null);
        String unit = normalizeReferenceUnit(tx.getUnit());
        String baseUnit = Optional.ofNullable(normalizeReferenceUnit(tx.getUnitBase()))
                .orElseGet(() -> item != null && item.getUnit() != null ? normalizeReferenceUnit(item.getUnit()) : unit);

        BigDecimal poBase = BigDecimal.ZERO;
        BigDecimal grBase = BigDecimal.ZERO;
        Set<String> poCodes = new LinkedHashSet<>();
        Set<String> grCodes = new LinkedHashSet<>();

        if (prPoLines != null) {
            for (PoTransaction pot : prPoLines) {
                poBase = poBase.add(convertReferenceQuantity(item, pot.getUnit(), MapUtils.safe(pot.getQuantity()), baseUnit));
                if (pot.getHeaderCode() != null) {
                    poCodes.add(pot.getHeaderCode());
                }

                List<RefUsage> grUsages = grUsageByPoId.get(pot.getId());
                if (!ObjectUtils.isEmpty(grUsages)) {
                    for (RefUsage ru : grUsages) {
                        grBase = grBase.add(convertReferenceQuantity(item, ru.getBaseUnit(), MapUtils.safe(ru.getBaseQuantity()), baseUnit));
                        if (ru.getTargetCode() != null) {
                            grCodes.add(ru.getTargetCode());
                        }
                    }
                } else if (directGrByPoId.containsKey(pot.getId())) {
                    for (GrTransaction grt : directGrByPoId.get(pot.getId())) {
                        grBase = grBase.add(convertReferenceQuantity(item, grt.getUnit(), MapUtils.safe(grt.getQuantity()), baseUnit));
                        if (grt.getHeaderCode() != null) {
                            grCodes.add(grt.getHeaderCode());
                        }
                    }
                }
            }
        }

        BigDecimal rate = calculateReferenceRate(item, unit, baseUnit);
        tx.setReferenceQuantity(ReferenceQuantityDTO.forPr(
                tx.getId(), unit, baseUnit,
                toDisplayQuantity(poBase, rate), poBase, poCodes,
                toDisplayQuantity(grBase, rate), grBase, grCodes
        ));
    }

    private BigDecimal calculateReferenceRate(ItemDTO item, String unit, String baseUnit) {
        if (unit == null || baseUnit == null) {
            return BigDecimal.ONE;
        }
        BigDecimal rate = convertReferenceQuantity(item, unit, BigDecimal.ONE, baseUnit);
        return rate.signum() > 0 ? rate : BigDecimal.ONE;
    }

    private BigDecimal toDisplayQuantity(BigDecimal baseQty, BigDecimal rate) {
        return (baseQty == null || baseQty.signum() == 0) ? BigDecimal.ZERO
                : baseQty.divide(rate, REFERENCE_QUANTITY_SCALE, RoundingMode.HALF_UP);
    }

    private Map<Long, ItemDTO> mapItemsById(Map<String, ItemDTO> itemsByCode) {
        if (itemsByCode == null || itemsByCode.isEmpty()) {
            return Collections.emptyMap();
        }
        return itemsByCode.values().stream()
                .filter(item -> item != null && item.getId() != null)
                .collect(Collectors.toMap(ItemDTO::getId, Function.identity(), (first, second) -> first));
    }

    private <T extends BaseTransactionDTO> void enrichTransactions(
            RequestContext context, List<T> transactions, Map<String, ItemDTO> itemsByCode,
            String type, BiConsumer<T, ReferenceQuantityDTO> setter) {
        if (transactions.isEmpty()) {
            return;
        }

        Set<String> codes = transactions.stream().map(BaseTransactionDTO::getHeaderCode)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, List<ReferenceQuantityDTO>> progress = referenceQuantities(context, type, codes);
        Map<SourceKey, List<ReferenceQuantityDTO>> byLine = new HashMap<>();
        progress.forEach((code, quantities) -> quantities.forEach(quantity ->
                byLine.computeIfAbsent(new SourceKey(type, code, quantity.sourceTransId()),
                        ignored -> new ArrayList<>()).add(quantity)));

        // Tai su dung item da nap theo batch o processBindData, khong goi API cho tung dong.
        Map<Long, ItemDTO> itemsById = itemsByCode.values().stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(ItemDTO::getId, Function.identity(), (first, second) -> first));
        for (T transaction : transactions) {
            ItemDTO item = itemsById.get(transaction.getItemId());
            if (item == null && transaction.getItemCode() != null) {
                item = itemsByCode.get(transaction.getItemCode());
            }
            SourceKey key = new SourceKey(type, transaction.getHeaderCode(), transaction.getId());
            setter.accept(transaction, lineProgress(transaction, item, byLine.getOrDefault(key, List.of())));
        }
    }

    private ReferenceQuantityDTO lineProgress(BaseTransactionDTO transaction, ItemDTO item,
                                              List<ReferenceQuantityDTO> quantities) {
        String unit = normalizeReferenceUnit(transaction.getUnit());
        String baseUnit = normalizeReferenceUnit(transaction.getUnitBase());
        if (baseUnit == null) {
            baseUnit = item == null ? unit : normalizeReferenceUnit(item.getUnit());
        }
        BigDecimal grBase = BigDecimal.ZERO;
        BigDecimal invBase = BigDecimal.ZERO;
        Set<String> grCodes = new LinkedHashSet<>();
        Set<String> invCodes = new LinkedHashSet<>();
        for (ReferenceQuantityDTO quantity : quantities) {
            // Chi cong sau khi dua usage ve cung don vi; khong lay phan tu dau roi bo du lieu.
            grBase = grBase.add(convertReferenceQuantity(item, quantity.baseUnit(), quantity.grQuantity(), baseUnit));
            invBase = invBase.add(convertReferenceQuantity(item, quantity.baseUnit(), quantity.invQuantity(), baseUnit));
            grCodes.addAll(quantity.grCodes());
            invCodes.addAll(quantity.invCodes());
        }

        BigDecimal grQuantity = BigDecimal.ZERO;
        BigDecimal invQuantity = BigDecimal.ZERO;
        BigDecimal rate = null;
        if (unit != null && baseUnit != null) {
            // Cung mot ty le cho so luong dong va usage; khong lay fallback 1 tu ton kho.
            rate = convertReferenceQuantity(item, unit, BigDecimal.ONE, baseUnit);
            if (rate.signum() <= 0) {
                throw missingItemExchange(item, unit, baseUnit);
            }
            transaction.setUnitBase(baseUnit);
            transaction.setRate(rate);
            if (transaction.getQuantity() != null) {
                transaction.setBaseQuantity(transaction.getQuantity().multiply(rate));
            }
        }
        if (grBase.signum() != 0 || invBase.signum() != 0) {
            if (rate == null) {
                if (unit == null) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_blank_source_unit);
                }
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_blank_item_base_unit,
                        item == null ? Objects.toString(transaction.getItemId(), "") : describeItem(item));
            }
            // Chia ve don vi dong, khong sinh canh quy doi nguoc; lam tron sau khi cong.
            grQuantity = grBase.divide(rate, REFERENCE_QUANTITY_SCALE, RoundingMode.HALF_UP);
            invQuantity = invBase.divide(rate, REFERENCE_QUANTITY_SCALE, RoundingMode.HALF_UP);
        }
        return new ReferenceQuantityDTO(transaction.getId(), unit, baseUnit,
                grQuantity, invQuantity, grBase, invBase, Set.copyOf(grCodes), Set.copyOf(invCodes));
    }

    private BigDecimal convertReferenceQuantity(ItemDTO item, String fromUnit,
                                                 BigDecimal quantity, String toUnit) {
        if (quantity.signum() == 0) {
            return BigDecimal.ZERO;
        }
        String sourceUnit = normalizeReferenceUnit(fromUnit);
        String targetUnit = normalizeReferenceUnit(toUnit);
        if (sourceUnit != null && targetUnit != null && sourceUnit.equalsIgnoreCase(targetUnit)) {
            return quantity;
        }
        return convertToBaseQuantity(item, sourceUnit, quantity, targetUnit);
    }

    private Map<String, List<com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO>> referenceQuantities(
            RequestContext context, String type, Set<String> codes) {
        if (codes.isEmpty()) return Map.of();
        List<RefUsage> first = refUsageRepo.findInventoryUsage(context.getCompanyId(), type, codes, ApplicationConstants.ENTITY_ACTIVE);
        boolean po = BusinessType.PO.getValue().equals(type);
        first = first.stream().filter(u -> (po ? BusinessType.GR.getValue() : INVENTORY_GR_TYPE).equals(u.getTargetType())).toList();
        Map<String, Map<QuantityKey, QuantityProgress>> result = new LinkedHashMap<>();
        Map<Long, RefUsage> poByGrLine = new HashMap<>();
        for (RefUsage ref : first) {
            QuantityProgress row = progress(result, ref.getSourceCode(), ref.getSourceTransId(), ref.getBaseUnit());
            if (po) {
                row.gr = row.gr.add(MapUtils.safe(ref.getBaseQuantity()));
                row.grCodes.add(ref.getTargetCode());
                poByGrLine.put(ref.getTargetTransId(), ref);
            } else {
                row.inv = row.inv.add(MapUtils.safe(ref.getBaseQuantity()));
                row.invCodes.add(ref.getTargetCode());
            }
        }
        if (po && !poByGrLine.isEmpty()) {
            Set<String> grCodes = first.stream().map(RefUsage::getTargetCode).collect(Collectors.toSet());
            // Join theo ID dong GR, khong nhan doi luong PO khi mot GR co nhieu INV.
            for (RefUsage inv : refUsageRepo.findInventoryUsage(context.getCompanyId(), BusinessType.GR.getValue(), grCodes, ApplicationConstants.ENTITY_ACTIVE)) {
                RefUsage source = poByGrLine.get(inv.getSourceTransId());
                if (source == null || !INVENTORY_GR_TYPE.equals(inv.getTargetType())
                        || !source.getTargetCode().equals(inv.getSourceCode())) continue;
                QuantityProgress row = progress(result, source.getSourceCode(), source.getSourceTransId(), inv.getBaseUnit());
                row.inv = row.inv.add(MapUtils.safe(inv.getBaseQuantity()));
                row.invCodes.add(inv.getTargetCode());
            }
        }
        Map<String, List<com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO>> mapped = new LinkedHashMap<>();
        result.forEach((code, rows) -> mapped.put(code, rows.entrySet().stream().map(entry ->
                new com.xdp.scm_po.sdk.dto.ReferenceQuantityDTO(entry.getKey().id(), entry.getKey().unit(),
                        entry.getValue().gr, entry.getValue().inv, Set.copyOf(entry.getValue().grCodes),
                        Set.copyOf(entry.getValue().invCodes))).toList()));
        return mapped;
    }

    private record QuantityKey(Long id, String unit) { }

    private static class QuantityProgress {
        BigDecimal gr = BigDecimal.ZERO;
        BigDecimal inv = BigDecimal.ZERO;
        final Set<String> grCodes = new LinkedHashSet<>();
        final Set<String> invCodes = new LinkedHashSet<>();
    }

    private QuantityProgress progress(Map<String, Map<QuantityKey, QuantityProgress>> result,
                                      String code, Long id, String unit) {
        return result.computeIfAbsent(code, ignored -> new LinkedHashMap<>())
                .computeIfAbsent(new QuantityKey(id, unit), ignored -> new QuantityProgress());
    }

    record SourceKey(String type, String code, Long transId) {
    }

    @Transactional(readOnly = true)
    public List<RefUsagePoDTO> inventoryUsage(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) return List.of();
        if (codes.size() > 200 || codes.contains("#")) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }
        return refUsageRepo.findInventoryUsage(context.getCompanyId(), BusinessType.GR.getValue(), codes,
                        ApplicationConstants.ENTITY_ACTIVE).stream()
                .filter(u -> com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType.INV_GR.getValue().equals(u.getTargetType()))
                .<RefUsagePoDTO>map(u -> RefUsagePoDTO.builder().sourceType(u.getSourceType()).sourceCode(u.getSourceCode())
                        .sourceTransId(u.getSourceTransId()).targetType(u.getTargetType()).targetCode(u.getTargetCode())
                        .targetTransId(u.getTargetTransId()).quantity(u.getQuantity()).unit(u.getUnit())
                        .baseQuantity(u.getBaseQuantity()).baseUnit(u.getBaseUnit()).build()).toList();
    }

    record ItemMaps(Map<Long, ItemDTO> itemById, Map<String, ItemDTO> itemByCode) {
    }

    @Getter
    @AllArgsConstructor
    static class SourceInfo {
        String sourceType;
        String sourceCode;
        Long sourceTransId;
        Long itemId;
        BigDecimal baseQuantity;
        String baseUnit;

        public BigDecimal getBaseQuantity() {
            return MapUtils.safe(baseQuantity);
        }
    }

    private SourceKey buildSourceKey(RefUsage usage) {
        return new SourceKey(
                usage.getSourceType(),
                usage.getSourceCode(),
                usage.getSourceTransId()
        );
    }

    @Transactional(readOnly = true)
    public TraceRefResponse traceRefs(RequestContext context, TraceRefRequest request) {
        TraceRefResponse response = new TraceRefResponse();
        if (request == null) return response;
        Long cid = context.getCompanyId();

        Set<String> poCodes = request.getPoCodes() != null ? request.getPoCodes().stream().filter(StringUtils::hasText).collect(Collectors.toSet()) : new HashSet<>();
        Set<String> grCodes = request.getGrCodes() != null ? request.getGrCodes().stream().filter(StringUtils::hasText).collect(Collectors.toSet()) : new HashSet<>();
        Set<String> invCodes = request.getInvCodes() != null ? request.getInvCodes().stream().filter(StringUtils::hasText).collect(Collectors.toSet()) : new HashSet<>();
        Set<String> invoiceDocNos = request.getInvoiceDocNos() != null ? request.getInvoiceDocNos().stream().filter(StringUtils::hasText).collect(Collectors.toSet()) : new HashSet<>();

        // 1. Truoc tien, neu co invoiceDocNos -> truy nguoc ra PO, GR tu ref_usage, va INV tu scm-inv-service
        if (!invoiceDocNos.isEmpty()) {
            List<Object[]> sourceRefs = refUsageRepo.findSourceRefsByInvoiceDocNos(cid, invoiceDocNos);
            for (Object[] row : sourceRefs) {
                String docNo = (String) row[0];
                String sourceType = (String) row[1];
                String sourceCode = (String) row[2];
                if (StringUtils.hasText(docNo) && StringUtils.hasText(sourceCode)) {
                    if ("PO".equalsIgnoreCase(sourceType)) {
                        response.getInvoiceToPoCodes().computeIfAbsent(docNo, k -> new ArrayList<>()).add(sourceCode);
                        poCodes.add(sourceCode);
                    } else if ("GR".equalsIgnoreCase(sourceType)) {
                        response.getInvoiceToGrCodes().computeIfAbsent(docNo, k -> new ArrayList<>()).add(sourceCode);
                        grCodes.add(sourceCode);
                    }
                }
            }

            // Lay INV cho invoices qua scm-inv-service
            Map<String, List<String>> invMap = invRefClient.findInvCodesByInvoices(cid, invoiceDocNos);
            if (invMap != null && !invMap.isEmpty()) {
                for (Map.Entry<String, List<String>> entry : invMap.entrySet()) {
                    if (entry.getValue() != null && !entry.getValue().isEmpty()) {
                        response.getInvoiceToInvCodes().put(entry.getKey(), new ArrayList<>(entry.getValue()));
                        invCodes.addAll(entry.getValue());
                    }
                }
            }
        }

        // 2. Tra cuu PO -> GR
        Map<String, Set<String>> poToGrMap = new HashMap<>();
        if (!poCodes.isEmpty()) {
            Set<String> grDirect = refUsageRepo.findGrCodesByPoCodes(cid, poCodes);
            if (grDirect != null) grCodes.addAll(grDirect);
            Set<String> txGrs = grTransactionRepo.findGrCodesByRefHeaderCodes(cid, poCodes);
            if (txGrs != null) grCodes.addAll(txGrs);
        }

        // 3. Tra cuu GR -> PO va GR -> INV
        Map<String, Set<String>> grToPoMap = new HashMap<>();
        Map<String, Set<String>> grToInvMap = new HashMap<>();
        if (!grCodes.isEmpty()) {
            List<Object[]> grAndPoRef = refUsageRepo.findGrAndPoCodesByGrCodes(cid, grCodes);
            for (Object[] row : grAndPoRef) {
                String g = (String) row[0];
                String p = (String) row[1];
                if (StringUtils.hasText(g) && StringUtils.hasText(p)) {
                    grToPoMap.computeIfAbsent(g, k -> new LinkedHashSet<>()).add(p);
                    poToGrMap.computeIfAbsent(p, k -> new LinkedHashSet<>()).add(g);
                }
            }
            List<Object[]> grAndPoTx = refUsageRepo.findGrAndPoCodesFromTransactions(cid, grCodes);
            for (Object[] row : grAndPoTx) {
                String g = (String) row[0];
                String p = (String) row[1];
                if (StringUtils.hasText(g) && StringUtils.hasText(p)) {
                    grToPoMap.computeIfAbsent(g, k -> new LinkedHashSet<>()).add(p);
                    poToGrMap.computeIfAbsent(p, k -> new LinkedHashSet<>()).add(g);
                }
            }

            // Lay INV cho GR
            List<Object[]> grRefs = refUsageRepo.findRefCodesByGrCodes(cid, grCodes);
            for (Object[] row : grRefs) {
                String g = (String) row[0];
                String targetType = (String) row[1];
                String targetCode = (String) row[2];
                if ("INV-GR".equalsIgnoreCase(targetType) && StringUtils.hasText(targetCode)) {
                    grToInvMap.computeIfAbsent(g, k -> new LinkedHashSet<>()).add(targetCode);
                    invCodes.add(targetCode);
                }
            }
        }

        // Gan ket qua poToGrCodes va poToInvCodes
        for (Map.Entry<String, Set<String>> entry : poToGrMap.entrySet()) {
            String p = entry.getKey();
            Set<String> grs = entry.getValue();
            response.getPoToGrCodes().put(p, new ArrayList<>(grs));

            // PO -> INV (thong qua tat ca cac GR cua PO)
            Set<String> invsForPo = new LinkedHashSet<>();
            for (String g : grs) {
                Set<String> invs = grToInvMap.get(g);
                if (invs != null) invsForPo.addAll(invs);
            }
            if (!invsForPo.isEmpty()) {
                response.getPoToInvCodes().put(p, new ArrayList<>(invsForPo));
            }
        }

        // Gan ket qua grToPoCodes va grToInvCodes
        for (Map.Entry<String, Set<String>> entry : grToPoMap.entrySet()) {
            response.getGrToPoCodes().put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }
        for (Map.Entry<String, Set<String>> entry : grToInvMap.entrySet()) {
            response.getGrToInvCodes().put(entry.getKey(), new ArrayList<>(entry.getValue()));
        }

        // 4. Tra cuu INV -> GR va INV -> PO
        Map<String, Set<String>> invToGrMap = new HashMap<>();
        if (!invCodes.isEmpty()) {
            List<Object[]> invGrRefs = refUsageRepo.findGrCodesByInvCodes(cid, invCodes);
            for (Object[] row : invGrRefs) {
                String g = (String) row[0];
                String inv = (String) row[1];
                if (StringUtils.hasText(g) && StringUtils.hasText(inv)) {
                    invToGrMap.computeIfAbsent(inv, k -> new LinkedHashSet<>()).add(g);
                    response.getInvToGrCodes().computeIfAbsent(inv, k -> new ArrayList<>()).add(g);
                    // INV -> PO qua GR
                    Set<String> pos = grToPoMap.get(g);
                    if (pos != null && !pos.isEmpty()) {
                        List<String> invPos = response.getInvToPoCodes().computeIfAbsent(inv, k -> new ArrayList<>());
                        for (String p : pos) {
                            if (!invPos.contains(p)) invPos.add(p);
                        }
                    }
                }
            }
        }

        // 5. TRA CUU HOA DON TRUC TIEP CHO PO, GR, INV
        // 5.1 Direct PO -> Invoice
        Map<String, Set<String>> directPoToInvoices = new HashMap<>();
        if (!poCodes.isEmpty()) {
            List<Object[]> poInvList = refUsageRepo.findInvoicesByPoCodes(cid, poCodes);
            for (Object[] row : poInvList) {
                String p = (String) row[0];
                String doc = (String) row[1];
                if (StringUtils.hasText(p) && StringUtils.hasText(doc)) {
                    directPoToInvoices.computeIfAbsent(p, k -> new LinkedHashSet<>()).add(doc);
                }
            }
        }

        // 5.2 Direct GR -> Invoice
        Map<String, Set<String>> directGrToInvoices = new HashMap<>();
        if (!grCodes.isEmpty()) {
            List<Object[]> grInvList = refUsageRepo.findInvoicesByGrCodes(cid, grCodes);
            for (Object[] row : grInvList) {
                String g = (String) row[0];
                String doc = (String) row[1];
                if (StringUtils.hasText(g) && StringUtils.hasText(doc)) {
                    directGrToInvoices.computeIfAbsent(g, k -> new LinkedHashSet<>()).add(doc);
                }
            }
        }

        // 5.3 Direct INV -> Invoice (qua scm-inv-service)
        Map<String, List<String>> directInvToInvoices = new HashMap<>();
        if (!invCodes.isEmpty()) {
            directInvToInvoices = invRefClient.findInvoicesByInvCodes(cid, invCodes);
        }

        // 6. TONG HOP HOAN CHINH poToInvoiceDocNos, grToInvoiceDocNos, invToInvoiceDocNos (DA CHIEU)
        // 6.1 PO -> Invoices: direct PO + Invoices cua cac GR thuoc PO + Invoices cua cac INV thuoc PO
        for (String p : poCodes) {
            Set<String> allDocsForPo = new LinkedHashSet<>();
            Set<String> direct = directPoToInvoices.get(p);
            if (direct != null) allDocsForPo.addAll(direct);

            List<String> grs = response.getPoToGrCodes().get(p);
            if (grs != null) {
                for (String g : grs) {
                    Set<String> grDocs = directGrToInvoices.get(g);
                    if (grDocs != null) allDocsForPo.addAll(grDocs);
                }
            }

            List<String> invs = response.getPoToInvCodes().get(p);
            if (invs != null) {
                for (String i : invs) {
                    List<String> invDocs = directInvToInvoices.get(i);
                    if (invDocs != null) allDocsForPo.addAll(invDocs);
                }
            }
            if (!allDocsForPo.isEmpty()) {
                response.getPoToInvoiceDocNos().put(p, new ArrayList<>(allDocsForPo));
            }
        }

        // 6.2 GR -> Invoices: direct GR + Invoices cua parent PO + Invoices cua cac INV thuoc GR
        for (String g : grCodes) {
            Set<String> allDocsForGr = new LinkedHashSet<>();
            Set<String> direct = directGrToInvoices.get(g);
            if (direct != null) allDocsForGr.addAll(direct);

            List<String> pos = response.getGrToPoCodes().get(g);
            if (pos != null) {
                for (String p : pos) {
                    Set<String> poDocs = directPoToInvoices.get(p);
                    if (poDocs != null) allDocsForGr.addAll(poDocs);
                }
            }

            List<String> invs = response.getGrToInvCodes().get(g);
            if (invs != null) {
                for (String i : invs) {
                    List<String> invDocs = directInvToInvoices.get(i);
                    if (invDocs != null) allDocsForGr.addAll(invDocs);
                }
            }
            if (!allDocsForGr.isEmpty()) {
                response.getGrToInvoiceDocNos().put(g, new ArrayList<>(allDocsForGr));
            }
        }

        // 6.3 INV -> Invoices: direct INV + Invoices cua GR sinh ra no + Invoices cua parent PO
        for (String i : invCodes) {
            Set<String> allDocsForInv = new LinkedHashSet<>();
            List<String> direct = directInvToInvoices.get(i);
            if (direct != null) allDocsForInv.addAll(direct);

            List<String> grs = response.getInvToGrCodes().get(i);
            if (grs != null) {
                for (String g : grs) {
                    Set<String> grDocs = directGrToInvoices.get(g);
                    if (grDocs != null) allDocsForInv.addAll(grDocs);
                }
            }

            List<String> pos = response.getInvToPoCodes().get(i);
            if (pos != null) {
                for (String p : pos) {
                    Set<String> poDocs = directPoToInvoices.get(p);
                    if (poDocs != null) allDocsForInv.addAll(poDocs);
                }
            }
            if (!allDocsForInv.isEmpty()) {
                response.getInvToInvoiceDocNos().put(i, new ArrayList<>(allDocsForInv));
            }
        }

        // 7. Dong bo nguoc lai cho invoiceDocNos neu hoa don co PO, GR, hoac INV
        for (String docNo : invoiceDocNos) {
            List<String> pos = response.getInvoiceToPoCodes().get(docNo);
            List<String> grs = response.getInvoiceToGrCodes().get(docNo);
            List<String> invs = response.getInvoiceToInvCodes().get(docNo);

            Set<String> allPos = new LinkedHashSet<>(pos != null ? pos : Collections.emptyList());
            Set<String> allGrs = new LinkedHashSet<>(grs != null ? grs : Collections.emptyList());
            Set<String> allInvs = new LinkedHashSet<>(invs != null ? invs : Collections.emptyList());

            // Tu PO tim them GR va INV
            for (String p : allPos) {
                List<String> gList = response.getPoToGrCodes().get(p);
                if (gList != null) allGrs.addAll(gList);
                List<String> iList = response.getPoToInvCodes().get(p);
                if (iList != null) allInvs.addAll(iList);
            }
            // Tu GR tim them PO va INV
            for (String g : allGrs) {
                List<String> pList = response.getGrToPoCodes().get(g);
                if (pList != null) allPos.addAll(pList);
                List<String> iList = response.getGrToInvCodes().get(g);
                if (iList != null) allInvs.addAll(iList);
            }
            // Tu INV tim them GR va PO
            for (String i : allInvs) {
                List<String> gList = response.getInvToGrCodes().get(i);
                if (gList != null) allGrs.addAll(gList);
                List<String> pList = response.getInvToPoCodes().get(i);
                if (pList != null) allPos.addAll(pList);
            }

            if (!allPos.isEmpty()) response.getInvoiceToPoCodes().put(docNo, new ArrayList<>(allPos));
            if (!allGrs.isEmpty()) response.getInvoiceToGrCodes().put(docNo, new ArrayList<>(allGrs));
            if (!allInvs.isEmpty()) response.getInvoiceToInvCodes().put(docNo, new ArrayList<>(allInvs));
        }

        return response;
    }

    public List<PoGrInvUsageDTO> getPoGrInvUsages(
            RequestContext context,
            Set<String> grHeaderCodes
    ) {
        if (ObjectUtils.isEmpty(grHeaderCodes)) {
            return List.of();
        }

        try (Stream<PoGrInvUsageProjection> stream =
                     refUsageRepo.findPoGrInvData(context.getCompanyId(), grHeaderCodes)) {
            List<PoGrInvUsageDTO> result = stream.map(PoGrInvUsageDTO::toDTO).toList();
            Map<Long, ItemDTO> items = entityReferenceResolver.getItemsMapByIds(context,
                    result.stream().map(PoGrInvUsageDTO::getPoItemId).filter(Objects::nonNull).collect(Collectors.toSet()));
            var sites = entityReferenceResolver.getSitesMapByIds(context,
                    result.stream().map(PoGrInvUsageDTO::getPoSiteId).filter(Objects::nonNull).collect(Collectors.toSet()));
            var warehouses = entityReferenceResolver.getWarehousesMapByIds(context,
                    result.stream().map(PoGrInvUsageDTO::getPoWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet()));
            result.forEach(row -> {
                ItemDTO item = items.get(row.getPoItemId());
                if (item != null) row.setPoItemCode(item.getCode());
                var site = sites.get(row.getPoSiteId());
                if (site != null) row.setPoSiteCode(site.getCode());
                var warehouse = warehouses.get(row.getPoWarehouseId());
                if (warehouse != null) row.setPoWarehouseCode(warehouse.getCode());
            });
            return result;
        }
    }

    @Transactional
    public Set<Long> applyPoReqGrRemaining(RequestContext context, List<PoTransactionDTO> transactions) {
        if (ObjectUtils.isEmpty(transactions)) {
            return Set.of();
        }

        Set<Long> transactionIds = transactions.stream()
                .map(PoTransactionDTO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, ItemDTO> items = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(mdCatalog.itemsWithExchangesByIds(
                context,
                transactions.stream().map(PoTransactionDTO::getItemId)
                        .filter(Objects::nonNull).collect(Collectors.toSet())
        ));
        List<RefUsage> usages = refUsageRepo.findActivePoReqGrUsages(context.getCompanyId(), transactionIds);
        Map<Long, List<RefUsage>> usagesBySource = usages.stream()
                .collect(Collectors.groupingBy(RefUsage::getSourceTransId));
        List<RefUsage> repaired = new ArrayList<>();
        Set<Long> remainingIds = new HashSet<>();

        for (PoTransactionDTO transaction : transactions) {
            ItemDTO item = items.get(transaction.getItemId());
            if (item == null) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item_with_id,
                        String.valueOf(transaction.getItemId())
                );
            }
            String baseUnit = normalizeNullableText(item.getUnit());
            BigDecimal sourceBase = convertToBaseQuantity(
                    item, transaction.getUnit(), transaction.getQuantity(), baseUnit
            );
            BigDecimal usedBase = BigDecimal.ZERO;

            for (RefUsage usage : usagesBySource.getOrDefault(transaction.getId(), List.of())) {
                BigDecimal usageBase = normalizeStoredBaseQuantity(item, usage, baseUnit);
                usedBase = usedBase.add(usageBase);
                if (!Objects.equals(usage.getBaseQuantity(), usageBase)
                        || !Objects.equals(usage.getBaseUnit(), baseUnit)) {
                    usage.setBaseQuantity(usageBase);
                    usage.setBaseUnit(baseUnit);
                    usage.setUpdateBy(context.getRequester());
                    usage.setModifiedDate(Instant.now());
                    repaired.add(usage);
                }
            }

            BigDecimal remainBase = sourceBase.subtract(usedBase).max(BigDecimal.ZERO);
            transaction.setUnitBase(baseUnit);
            transaction.setBaseQuantity(sourceBase);
            transaction.setUsedQtyAtTime(convertToBaseQuantity(item, baseUnit, usedBase, transaction.getUnit()));
            transaction.setRemainQtyAtTime(convertToBaseQuantity(item, baseUnit, remainBase, transaction.getUnit()));
            if (remainBase.compareTo(EPSILON) > 0) {
                remainingIds.add(transaction.getId());
            }
        }

        if (!repaired.isEmpty()) {
            refUsageRepo.saveAll(repaired);
        }
        return remainingIds;
    }

    private BigDecimal normalizeStoredBaseQuantity(ItemDTO item, RefUsage usage, String expectedBaseUnit) {
        BigDecimal stored = MapUtils.safe(usage.getBaseQuantity());
        String storedBaseUnit = normalizeNullableText(usage.getBaseUnit());
        if (stored.compareTo(BigDecimal.ZERO) > 0 && expectedBaseUnit != null
                && expectedBaseUnit.equalsIgnoreCase(storedBaseUnit)) {
            return stored;
        }
        return convertToBaseQuantity(item, usage.getUnit(), usage.getQuantity(), expectedBaseUnit);
    }

    @Transactional
    public void processSave(RequestContext context, List<RefUsagePoDTO> DTOs) {
        validateAndSave(context, DTOs, true);
    }

    @Transactional
    public void validateInventoryUsage(RequestContext context, List<RefUsagePoDTO> DTOs) {
        // Nhap chi kiem tra; khong tao ref_usage truoc khi gui duyet.
        validateAndSave(context, DTOs, false);
    }

    private void validateAndSave(RequestContext context, List<RefUsagePoDTO> DTOs, boolean save) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return;
        }

        sanitizeTextFields(DTOs);

        Set<Long> grIds = DTOs.stream()
                .filter(dto -> BusinessType.GR.getValue().equals(dto.getSourceType()))
                .map(RefUsagePoDTO::getSourceTransId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!grIds.isEmpty()) {
            grTransactionRepo.lockInventorySources(context.getCompanyId(), grIds);
        }

        for (RefUsagePoDTO dto : DTOs) {
            if (dto.getQuantity() == null || dto.getQuantity().signum() <= 0) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_check_value_quantity);
            }
        }

        // Nhom theo Source
        Map<SourceKey, List<RefUsagePoDTO>> grouped = DTOs.stream()
                .collect(Collectors.groupingBy(dto ->
                        new SourceKey(dto.getSourceType(), dto.getSourceCode(), dto.getSourceTransId())
                ));

        // Validate
        Map<String, RefUsage> existingUsageMap = validateAndLoadUsages(context, DTOs);

        // Load du lieu nguon
        Map<SourceKey, SourceInfo> sourceMap = loadSourceInfo(context, grouped.keySet());
        if (!grIds.isEmpty()) {
            Set<String> grCodes = DTOs.stream().filter(dto -> BusinessType.GR.getValue().equals(dto.getSourceType()))
                    .map(RefUsagePoDTO::getSourceCode).collect(Collectors.toSet());
            Set<Long> approvedIds = grTransactionRepo.inventoryLines(context.getCompanyId(), grCodes, ApplicationConstants.STATUS_APPROVED)
                    .stream().map(GrTransaction::getId).collect(Collectors.toSet());
            sourceMap.entrySet().removeIf(entry -> BusinessType.GR.getValue().equals(entry.getKey().type())
                    && !approvedIds.contains(entry.getKey().transId()));
        }

        // Load du lieu Item
        ItemMaps itemMaps = loadTargetItems(context, DTOs);
        Map<SourceKey, BigDecimal> usedMap = loadUsedQuantity(context, DTOs, sourceMap, itemMaps);

        // Validate
        for (var entry : grouped.entrySet()) {
            SourceKey key = entry.getKey();
            List<RefUsagePoDTO> list = entry.getValue();

            SourceInfo source = sourceMap.get(key);
            if (ObjectUtils.isEmpty(source)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_source_with_key, key);
            }

            BigDecimal used = usedMap.getOrDefault(key, BigDecimal.ZERO);
            BigDecimal requestBase = BigDecimal.ZERO;

            for (RefUsagePoDTO dto : list) {
                ItemDTO itemDTO = resolveTargetItem(dto, itemMaps);
                if (!Objects.equals(source.getItemId(), itemDTO.getId())) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_source_with_key, key);
                }
                convertDTOToBase(dto, itemDTO);

                // Thay the luong cua chinh dong dich, khong cong lai khi goi lap.
                RefUsage existing = existingUsageMap.get(dto.buildUsageKey());
                if (existing != null && Objects.equals(existing.getStatus(), ApplicationConstants.ENTITY_ACTIVE)) {
                    used = used.subtract(normalizeStoredBaseQuantity(itemDTO, existing, source.getBaseUnit()));
                }

                if (dto.getBaseQuantity() != null) {
                    requestBase = requestBase.add(dto.getBaseQuantity());
                }
            }

            BigDecimal remain = source.getBaseQuantity().subtract(used);

            BigDecimal tolerance = BusinessType.GR.getValue().equals(key.type())
                    ? BigDecimal.ZERO : EPSILON;
            if (requestBase.compareTo(remain.add(tolerance)) > 0) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_check_value_remain_quantity,
                        key.type(),
                        key.code(),
                        source.getBaseUnit(),
                        remain,
                        requestBase
                );
            }
        }

        if (!save) {
            return;
        }

        // Luu du lieu
        List<RefUsage> entities =
                DTOs.stream()
                        .map(dto -> {
                            String key = dto.buildUsageKey();
                            RefUsage existing = existingUsageMap.get(key);
                            if (ObjectUtils.isNotEmpty(existing)) {
                                existing.update(context, dto);
                                existing.setStatus(ApplicationConstants.ENTITY_ACTIVE);
                                return existing;
                            }
                            return RefUsage.of(context, dto);
                        })
                        .toList();

        refUsageRepo.saveAll(entities);
    }

    @Transactional
    public void processCancel(RequestContext context, List<RefUsagePoDTO> DTOs) {
        processCancelInternal(context, DTOs, -1, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional
    public void releaseInventoryUsage(RequestContext context, List<RefUsagePoDTO> usages) {
        if (ObjectUtils.isEmpty(usages)) return;
        sanitizeTextFields(usages);
        Set<Long> ids = usages.stream().filter(u -> BusinessType.GR.getValue().equals(u.getSourceType()))
                .map(RefUsagePoDTO::getSourceTransId).collect(Collectors.toSet());
        if (!ids.isEmpty()) grTransactionRepo.lockInventorySources(context.getCompanyId(), ids);
        Map<String, RefUsage> existing = validateAndLoadUsages(context, usages);
        for (RefUsagePoDTO dto : usages) {
            RefUsage usage = existing.get(dto.buildUsageKey());
            if (usage == null) continue;
            // Go dung lien ket dich; goi lap khong tru them so luong.
            usage.setStatus(ApplicationConstants.ENTITY_INACTIVE);
            usage.setQuantity(BigDecimal.ZERO);
            usage.setBaseQuantity(BigDecimal.ZERO);
            usage.setModifiedDate(context.getRequestTime());
            usage.setUpdateBy(context.getRequester());
        }
        refUsageRepo.saveAll(existing.values());
    }

    @Transactional
    public void processCancelRollback(RequestContext context, List<RefUsagePoDTO> DTOs) {
        processCancelInternal(context, DTOs, +1, ApplicationConstants.ENTITY_ACTIVE);
    }

    private void processCancelInternal(
            RequestContext context,
            List<RefUsagePoDTO> DTOs,
            int sign,
            Integer findStatus
    ) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return;
        }

        sanitizeTextFields(DTOs);

        Map<SourceKey, List<RefUsagePoDTO>> grouped = DTOs.stream()
                .collect(Collectors.groupingBy(dto ->
                        new SourceKey(
                                dto.getSourceType(),
                                dto.getSourceCode(),
                                dto.getSourceTransId()
                        )
                ));

        Map<SourceKey, SourceInfo> sourceMap = loadSourceInfo(context, grouped.keySet());

        ItemMaps itemMaps = loadTargetItems(context, DTOs);

        Map<String, RefUsage> usageMap = loadRefUsageForCancel(
                context,
                DTOs,
                findStatus
        );

        for (RefUsagePoDTO dto : DTOs) {
            String key = dto.buildUsageKey();

            RefUsage usage = usageMap.get(key);
            if (ObjectUtils.isEmpty(usage)) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_not_found,
                        key
                );
            }

            ItemDTO item = resolveTargetItem(dto, itemMaps);
            String baseUnit = normalizeNullableText(item.getUnit());
            BigDecimal currentBaseQuantity = normalizeStoredBaseQuantity(item, usage, baseUnit);
            usage.setBaseQuantity(currentBaseQuantity);
            usage.setBaseUnit(baseUnit);

            BigDecimal baseDelta = convertToBaseQuantity(
                    item, dto.getUnit(), dto.getQuantity(), baseUnit
            );
            BigDecimal quantityDelta = Optional.ofNullable(dto.getQuantity()).orElse(BigDecimal.ZERO);

            BigDecimal newBaseQuantity =
                    currentBaseQuantity.add(BigDecimal.valueOf(sign).multiply(baseDelta));
            BigDecimal newQuantity =
                    Optional.ofNullable(usage.getQuantity()).orElse(BigDecimal.ZERO)
                            .add(quantityDelta.multiply(BigDecimal.valueOf(sign)));

            if (newBaseQuantity.compareTo(EPSILON.negate()) < 0
                    || newQuantity.compareTo(EPSILON.negate()) < 0) {

                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_check_value_cancel_overflow,
                        key,
                        baseDelta,
                        usage.getBaseQuantity()
                );
            }

            usage.setBaseQuantity(newBaseQuantity.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : newBaseQuantity);
            usage.setQuantity(newQuantity.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : newQuantity);

            if (usage.getBaseQuantity().compareTo(EPSILON) <= 0
                    || usage.getQuantity().compareTo(EPSILON) <= 0) {

                usage.setBaseQuantity(BigDecimal.ZERO);
                usage.setQuantity(BigDecimal.ZERO);
                usage.setStatus(ApplicationConstants.ENTITY_INACTIVE);
            } else {
                usage.setStatus(ApplicationConstants.ENTITY_ACTIVE);
            }

            usage.setUpdateBy(context.getRequester());
            usage.setModifiedDate(Instant.now());
        }

        validateTotalUsageAfterChange(sourceMap, usageMap);

        refUsageRepo.saveAll(usageMap.values());
    }

    private Map<String, RefUsage> loadRefUsageForCancel(
            RequestContext context,
            List<RefUsagePoDTO> DTOs,
            Integer status
    ) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return Map.of();
        }

        Set<String> usedSourceKeys = DTOs.stream()
                .map(RefUsagePoDTO::buildUsedSourceKey)
                .collect(Collectors.toSet());

        if (ObjectUtils.isEmpty(usedSourceKeys)) {
            return Map.of();
        }

        try (Stream<RefUsage> stream = refUsageRepo.findByUsedSources(
                context.getCompanyId(),
                usedSourceKeys,
                status
        )) {
            return stream.collect(Collectors.toMap(
                    RefUsage::buildUsageKey,
                    Function.identity(),
                    this::chooseLatestUsage
            ));
        }
    }

    private void validateTotalUsageAfterChange(
            Map<SourceKey, SourceInfo> sourceMap,
            Map<String, RefUsage> usageMap
    ) {
        Map<SourceKey, BigDecimal> totalUsageBySource = new HashMap<>();

        for (RefUsage usage : usageMap.values()) {
            if (!ApplicationConstants.ENTITY_ACTIVE.equals(usage.getStatus())) {
                continue;
            }

            SourceKey sourceKey = buildSourceKey(usage);

            totalUsageBySource.merge(
                    sourceKey,
                    Optional.ofNullable(usage.getBaseQuantity()).orElse(BigDecimal.ZERO),
                    BigDecimal::add
            );
        }

        for (Map.Entry<SourceKey, BigDecimal> entry : totalUsageBySource.entrySet()) {
            SourceInfo source = sourceMap.get(entry.getKey());

            if (ObjectUtils.isEmpty(source)) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_not_found_source_with_key,
                        entry.getKey()
                );
            }

            if (entry.getValue().compareTo(source.getBaseQuantity().add(EPSILON)) > 0) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_check_value_cancel_overflow,
                        entry.getKey(),
                        entry.getValue(),
                        source.getBaseQuantity()
                );
            }
        }
    }

    private Map<String, RefUsage> loadRefUsageForRollback(
            RequestContext context,
            List<RefUsagePoDTO> DTOs
    ) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return Map.of();
        }

        Set<String> usedSourceKeys = DTOs.stream()
                .map(RefUsagePoDTO::buildUsedSourceKey)
                .collect(Collectors.toSet());

        try (Stream<RefUsage> stream = refUsageRepo.findByUsedSources(
                context.getCompanyId(),
                usedSourceKeys,
                -1
        )) {
            return stream.collect(Collectors.toMap(
                    RefUsage::buildUsageKey,
                    Function.identity(),
                    this::chooseLatestUsage
            ));
        }
    }

    private RefUsage chooseLatestUsage(RefUsage a, RefUsage b) {
        // Uu tien active truoc
        int statusA = Optional.ofNullable(a.getStatus()).orElse(0);
        int statusB = Optional.ofNullable(b.getStatus()).orElse(0);

        if (statusA != statusB) {
            return statusA > statusB ? a : b;
        }

        // Sau do uu tien modifiedDate moi hon
        Instant modifiedA = a.getModifiedDate();
        Instant modifiedB = b.getModifiedDate();

        if (modifiedA != null && modifiedB != null) {
            int cmp = modifiedA.compareTo(modifiedB);
            if (cmp != 0) {
                return cmp > 0 ? a : b;
            }
        } else if (modifiedA != null) {
            return a;
        } else if (modifiedB != null) {
            return b;
        }

        // Cuoi cung uu tien ID lon hon
        Long idA = a.getId();
        Long idB = b.getId();

        if (idA == null) return b;
        if (idB == null) return a;

        return idA > idB ? a : b;
    }

    /*@Transactional
    public void processCancel(RequestContext context, List<RefUsagePoDTO> DTOs) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return;
        }

        Map<SourceKey, List<RefUsagePoDTO>> grouped = DTOs.stream()
                .collect(Collectors.groupingBy(dto ->
                        new SourceKey(dto.getSourceType(), dto.getSourceCode(), dto.getSourceTransId())
                ));

        Map<SourceKey, SourceInfo> sourceMap = loadSourceInfo(context, grouped.keySet());

        ItemMaps itemMaps = loadTargetItems(context, DTOs);

        Map<String, RefUsage> usageMap = loadActiveRefUsage(context, DTOs);

        // Cancel
        for (RefUsagePoDTO dto : DTOs) {
            String key = dto.buildUsageKey();

            RefUsage usage = usageMap.get(key);
            if (ObjectUtils.isEmpty(usage)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found, key);
            }

            ItemDTO item = resolveTargetItem(dto, itemMaps);

            validateItemExchanges(item, dto.getUnit(), usage.getBaseUnit());

            Map<String, Double> exchange = ItemExchangeConversionEngine.convertToAll(item, dto.getUnit(), dto.getQuantity());

            double cancelBaseQuantity = exchange.getOrDefault(usage.getBaseUnit(), 0.0);
            double remain = usage.getBaseQuantity() - cancelBaseQuantity;

            if (remain < -EPSILON) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_check_value_cancel_overflow,
                        key,
                        cancelBaseQuantity,
                        usage.getBaseQuantity()
                );
            }

            usage.setBaseQuantity(Math.max(0, remain));
            usage.setQuantity(usage.getQuantity() - dto.getQuantity());

            if (usage.getBaseQuantity() == 0 || usage.getQuantity() == 0) {
                log.info("Usage cancel with negative quantity, set to 0. UsageKey: {}, baseQuantity: {}, quantity: {}",
                        key, usage.getBaseQuantity(), usage.getQuantity());
                usage.setStatus(ApplicationConstants.ENTITY_INACTIVE);
            }
        }

        // Check Total
        Map<SourceKey, Double> totalUsageBySource = new HashMap<>();

        for (RefUsage usage : usageMap.values()) {
            SourceKey sourceKey = buildSourceKey(usage);
            totalUsageBySource.merge(sourceKey, usage.getBaseQuantity(), Double::sum);
        }

        for (Map.Entry<SourceKey, Double> entry : totalUsageBySource.entrySet()) {
            SourceInfo source = sourceMap.get(entry.getKey());
            if (ObjectUtils.isEmpty(source)) continue;

            if (entry.getValue() > source.getBaseQuantity() + EPSILON) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_check_value_cancel_overflow,
                        entry.getKey(),
                        entry.getValue(),
                        source.getBaseQuantity()
                );
            }
        }

        refUsageRepo.saveAll(usageMap.values());
    }*/

    /*@Transactional
    public void processCancelRollback(RequestContext context, List<RefUsagePoDTO> DTOs) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return;
        }

        // Nhom theo Source de load source info
        Map<SourceKey, List<RefUsagePoDTO>> grouped = DTOs.stream()
                .collect(Collectors.groupingBy(dto ->
                        new SourceKey(
                                dto.getSourceType(),
                                dto.getSourceCode(),
                                dto.getSourceTransId()
                        )
                ));

        // Load source: PR / PO / GR...
        Map<SourceKey, SourceInfo> sourceMap = loadSourceInfo(context, grouped.keySet());

        // Load item cua target de convert quantity ve base unit
        ItemMaps itemMaps = loadTargetItems(context, DTOs);

        // Load ref_usage theo used source
        Map<String, RefUsage> usageMap = loadRefUsageForRollback(context, DTOs);

        // Rollback tung DTO
        for (RefUsagePoDTO dto : DTOs) {
            String key = dto.buildUsageKey();

            RefUsage usage = usageMap.get(key);
            if (ObjectUtils.isEmpty(usage)) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_not_found,
                        key
                );
            }

            ItemDTO item = resolveTargetItem(dto, itemMaps);

            validateItemExchanges(item, dto.getUnit(), usage.getBaseUnit());

            Map<String, Double> exchange =
                    ItemExchangeConversionEngine.convertToAll(item, dto.getUnit(), dto.getQuantity());

            double rollbackBaseQuantity =
                    exchange.getOrDefault(usage.getBaseUnit(), 0.0);

            usage.setBaseQuantity(
                    Optional.ofNullable(usage.getBaseQuantity()).orElse(0.0) + rollbackBaseQuantity
            );

            usage.setQuantity(
                    Optional.ofNullable(usage.getQuantity()).orElse(0.0) +
                            Optional.ofNullable(dto.getQuantity()).orElse(0.0)
            );

            usage.setStatus(ApplicationConstants.ENTITY_ACTIVE);
            usage.setUpdateBy(context.getRequester());
            usage.setModifiedDate(now);
        }

        // Validate tong sau khi rollback khong vuot source
        Map<SourceKey, Double> totalUsageBySource = new HashMap<>();

        for (RefUsage usage : usageMap.values()) {
            if (!ApplicationConstants.ENTITY_ACTIVE.equals(usage.getStatus())) {
                continue;
            }

            SourceKey sourceKey = buildSourceKey(usage);

            totalUsageBySource.merge(
                    sourceKey,
                    Optional.ofNullable(usage.getBaseQuantity()).orElse(0.0),
                    Double::sum
            );
        }

        for (Map.Entry<SourceKey, Double> entry : totalUsageBySource.entrySet()) {
            SourceInfo source = sourceMap.get(entry.getKey());

            if (ObjectUtils.isEmpty(source)) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_not_found_source_with_key,
                        entry.getKey()
                );
            }

            if (entry.getValue() > source.getBaseQuantity() + EPSILON) {
                throw new BusinessException(
                        ApplicationConstants.ValidationCode.ref_usage_validate_check_value_remain_quantity,
                        entry.getKey().type(),
                        entry.getKey().code(),
                        source.getBaseUnit(),
                        source.getBaseQuantity(),
                        entry.getValue()
                );
            }
        }

        refUsageRepo.saveAll(usageMap.values());
    }*/

    private Map<String, RefUsage> validateAndLoadUsages(
            RequestContext context,
            List<RefUsagePoDTO> DTOs
    ) {
        Set<String> usageKeys = new HashSet<>();
        if (ObjectUtils.isNotEmpty(DTOs)) {
            for (RefUsagePoDTO dto : DTOs) {
                String key = dto.buildUsageKey();
                if (!usageKeys.add(key)) {
                    throw new BusinessException(
                            ApplicationConstants.ValidationCode.ref_usage_validate_exists_data_with_key,
                            key
                    );
                }
            }
        }

        Map<String, RefUsage> usageMap = new HashMap<>();

        try (Stream<RefUsage> stream = refUsageRepo.findExistingUsageKeys(context.getCompanyId(), usageKeys)) {
            stream.forEach(usage -> {
                usageMap.put(usage.buildUsageKey(), usage);
            });
        }

        return usageMap;
    }

    private Map<SourceKey, BigDecimal> loadUsedQuantity(
            RequestContext context,
            List<RefUsagePoDTO> DTOs,
            Map<SourceKey, SourceInfo> sources,
            ItemMaps items
    ) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return Map.of();
        }

        Set<String> usedSourceKeys = DTOs.stream().map(RefUsagePoDTO::buildUsedSourceKey).collect(Collectors.toSet());

        try (Stream<RefUsage> usages = refUsageRepo.findByUsedSources(
                        context.getCompanyId(),
                        usedSourceKeys,
                        ApplicationConstants.ENTITY_ACTIVE
                )) {
            Map<SourceKey, BigDecimal> result = new HashMap<>();
            usages.forEach(usage -> {
                SourceKey key = buildSourceKey(usage);
                SourceInfo source = sources.get(key);
                if (source == null) return;
                ItemDTO item = items.itemById().get(source.getItemId());
                if (item == null) item = items.itemByCode().values().stream()
                        .filter(value -> Objects.equals(value.getId(), source.getItemId())).findFirst().orElse(null);
                // Usage cu thieu snapshot base van phai duoc tinh vao han muc.
                result.merge(key, normalizeStoredBaseQuantity(item, usage, source.getBaseUnit()), BigDecimal::add);
            });
            return result;
        }
    }

    private Map<String, RefUsage> loadActiveRefUsage(
            RequestContext context,
            List<RefUsagePoDTO> DTOs
    ) {
        if (ObjectUtils.isEmpty(DTOs)) {
            return Map.of();
        }

        Set<String> usedSourceKeys = DTOs.stream().map(RefUsagePoDTO::buildUsedSourceKey).collect(Collectors.toSet());

        return refUsageRepo
                .findByUsedSources(context.getCompanyId(), usedSourceKeys, ApplicationConstants.ENTITY_ACTIVE)
                .filter(u -> ObjectUtils.isNotEmpty(u.getBaseQuantity()))
                .collect(Collectors.toMap(
                        RefUsage::buildUsageKey,
                        Function.identity(),
                        (u1, u2) -> u1
                ));
    }

    private Map<SourceKey, SourceInfo> loadSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> result = new HashMap<>();

        Map<String, Set<SourceKey>> grouped =
                keys.stream().collect(Collectors.groupingBy(SourceKey::type, Collectors.toSet()));

        grouped.forEach((type, typeKeys) -> {
            if (BusinessType.PR.getValue().equals(type)) {
                result.putAll(loadPrSourceInfo(context, typeKeys));
            } else if (BusinessType.PO.getValue().equals(type)) {
                result.putAll(loadPoSourceInfo(context, typeKeys));
            } else if (BusinessType.GR.getValue().equals(type)) {
                result.putAll(loadGrSourceInfo(context, typeKeys));
            }
        });
        return result;
    }

    private Map<SourceKey, SourceInfo> loadPrSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> map = new HashMap<>();

        Set<Long> transIds = keys.stream().map(SourceKey::transId).collect(Collectors.toSet());

        if (transIds.isEmpty()) return map;

        List<PrTransaction> prTransactions = prTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), transIds).toList();

        Set<Long> itemIds = prTransactions.stream().map(PrTransaction::getItemId).collect(Collectors.toSet());
        Map<Long, ItemDTO> itemMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                mdCatalog.itemsWithExchangesByIds(context, itemIds));

        for (PrTransaction pr : prTransactions) {
            ItemDTO item = itemMap.get(pr.getItemId());

            String baseUnit = item != null ? item.getUnit() : null;
            BigDecimal baseQty = convertToBaseQuantity(item, pr.getUnit(), pr.getQuantity(), baseUnit);

            SourceKey key = new SourceKey(BusinessType.PR.getValue(), pr.getHeaderCode(), pr.getId());

            map.put(key,
                    new SourceInfo(
                            BusinessType.PR.getValue(),
                            pr.getHeaderCode(),
                            pr.getId(),
                            pr.getItemId(),
                            baseQty,
                            baseUnit
                    )
            );
        }
        return map;
    }

    private Map<SourceKey, SourceInfo> loadPoSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> map = new HashMap<>();

        Set<Long> transIds = keys.stream()
                .map(SourceKey::transId)
                .collect(Collectors.toSet());

        if (transIds.isEmpty()) return map;

        List<PoTransaction> poTransactions = poTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), transIds).toList();

        Set<Long> itemIds = poTransactions.stream().map(PoTransaction::getItemId).collect(Collectors.toSet());
        Map<Long, ItemDTO> itemMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                mdCatalog.itemsWithExchangesByIds(context, itemIds));

        for (PoTransaction po : poTransactions) {
            ItemDTO item = itemMap.get(po.getItemId());

            String baseUnit = item != null ? item.getUnit() : null;
            BigDecimal baseQty = convertToBaseQuantity(item, po.getUnit(), po.getQuantity(), baseUnit);

            SourceKey key = new SourceKey(BusinessType.PO.getValue(), po.getHeaderCode(), po.getId());

            map.put(key,
                    new SourceInfo(
                            BusinessType.PO.getValue(),
                            po.getHeaderCode(),
                            po.getId(),
                            po.getItemId(),
                            baseQty,
                            baseUnit
                    )
            );
        }
        return map;
    }

    private Map<SourceKey, SourceInfo> loadGrSourceInfo(
            RequestContext context,
            Set<SourceKey> keys
    ) {
        Map<SourceKey, SourceInfo> map = new HashMap<>();

        Set<Long> transIds = keys.stream()
                .map(SourceKey::transId)
                .collect(Collectors.toSet());

        if (transIds.isEmpty()) return map;

        List<GrTransaction> grTransactions = grTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), transIds).toList();

        Set<Long> poIds = grTransactions.stream().map(GrTransaction::getRefId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, PoTransaction> poSources = new HashMap<>();
        if (!poIds.isEmpty()) {
            try (Stream<PoTransaction> stream = poTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), poIds)) {
                stream.forEach(po -> poSources.put(po.getId(), po));
            }
        }
        for (GrTransaction gr : grTransactions) {
            boolean hasCode = StringUtils.hasText(gr.getRefHeaderCode());
            if (hasCode != (gr.getRefId() != null)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_source_with_key, gr.getCode());
            }
            if (hasCode) {
                PoTransaction po = poSources.get(gr.getRefId());
                if (po == null || !gr.getRefHeaderCode().equals(po.getHeaderCode()) || !Objects.equals(gr.getItemId(), po.getItemId())) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_source_with_key, gr.getCode());
                }
            }
        }

        Set<Long> itemIds = grTransactions.stream().map(GrTransaction::getItemId).collect(Collectors.toSet());
        Map<Long, ItemDTO> itemMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                mdCatalog.itemsWithExchangesByIds(context, itemIds));

        for (GrTransaction gr : grTransactions) {
            ItemDTO item = itemMap.get(gr.getItemId());

            String baseUnit = item != null ? item.getUnit() : null;
            BigDecimal baseQty = convertToBaseQuantity(item, gr.getUnit(), gr.getQuantity(), baseUnit);

            SourceKey key = new SourceKey(BusinessType.GR.getValue(), gr.getHeaderCode(), gr.getId());

            map.put(key,
                    new SourceInfo(
                            BusinessType.GR.getValue(),
                            gr.getHeaderCode(),
                            gr.getId(),
                            gr.getItemId(),
                            baseQty,
                            baseUnit
                    )
            );
        }
        return map;
    }

    private void convertDTOToBase(RefUsagePoDTO dto, ItemDTO itemDTO) {
        String baseUnit = itemDTO != null ? normalizeNullableText(itemDTO.getUnit()) : null;
        dto.setBaseUnit(baseUnit);
        dto.setBaseQuantity(convertToBaseQuantity(itemDTO, dto.getUnit(), dto.getQuantity(), baseUnit));
    }

    static BigDecimal convertToBaseQuantity(ItemDTO item, String unit, BigDecimal quantity, String baseUnit) {
        if (item == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item);
        }

        String normalizedUnit = normalizeReferenceUnit(unit);
        String normalizedBaseUnit = normalizeReferenceUnit(baseUnit);
        BigDecimal safeQuantity = MapUtils.safe(quantity);
        if (!StringUtils.hasText(normalizedUnit) || !StringUtils.hasText(normalizedBaseUnit)) {
            throw missingItemExchange(item, normalizedUnit, normalizedBaseUnit);
        }
        if (normalizedUnit.equalsIgnoreCase(normalizedBaseUnit)) {
            return safeQuantity;
        }

        validateItemExchanges(item, normalizedUnit, normalizedBaseUnit);

        Map<String, BigDecimal> exchange = ItemExchangeConversionEngine.convertToAll(item, normalizedUnit, safeQuantity);
        BigDecimal converted = exchange != null ? exchange.get(normalizedBaseUnit) : null;
        if (converted == null && normalizedUnit.equalsIgnoreCase(item.getUnit())) {
            // Từ lượng cơ sở về đơn vị dòng: dùng tỷ lệ dòng -> cơ sở đã khai báo,
            // tương thích SDK chỉ quy đổi một chiều; giữ HALF_UP/scale của tham chiếu PO.
            BigDecimal rate = ItemExchangeConversionEngine.convertToAll(item, normalizedBaseUnit, BigDecimal.ONE).get(normalizedUnit);
            if (rate != null && rate.signum() > 0) {
                converted = safeQuantity.divide(rate, REFERENCE_QUANTITY_SCALE, RoundingMode.HALF_UP);
            }
        }
        if (converted == null) {
            throw missingItemExchange(item, normalizedUnit, normalizedBaseUnit);
        }
        return converted;
    }

    private static String normalizeReferenceUnit(String unit) {
        // Dong bo khoa tra cuu voi UnitConverter: trim va viet hoa ma don vi.
        String normalized = normalizeNullableText(unit);
        return normalized == null ? null : normalized.trim().toUpperCase(Locale.ROOT);
    }

    private static void validateItemExchanges(ItemDTO item, String unit, String baseUnit) {
        if (StringUtils.hasText(unit)
                && StringUtils.hasText(baseUnit)
                && unit.equalsIgnoreCase(baseUnit)) {
            return;
        }
        if (ObjectUtils.isNotEmpty(item.getExchanges())) {
            return;
        }
        log.warn(
                "RefUsagePo quantity conversion rejected because item exchanges are empty: "
                        + "itemId={}, itemCode={}, fromUnit={}, toUnit={}",
                item.getId(), item.getCode(), unit, baseUnit
        );
        throw missingItemExchange(item, unit, baseUnit);
    }

    private static BusinessException missingItemExchange(ItemDTO item, String unit, String baseUnit) {
        return new BusinessException(
                ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item_exchange_detail,
                describeItem(item),
                Objects.toString(unit, "<trống>"),
                Objects.toString(baseUnit, "<trống>")
        );
    }

    static String describeItem(ItemDTO item) {
        String itemDisplay = Stream.of(
                        normalizeNullableText(item.getCode()),
                        normalizeNullableText(item.getName())
                )
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" - "));
        if (!StringUtils.hasText(itemDisplay)) {
            itemDisplay = "ID: " + item.getId();
        } else if (item.getId() != null) {
            itemDisplay += " (ID: " + item.getId() + ")";
        }
        return itemDisplay;
    }

    private void sanitizeTextFields(List<RefUsagePoDTO> DTOs) {
        int sanitizedRecords = 0;

        for (RefUsagePoDTO dto : DTOs) {
            Map<String, String> originalValues = new LinkedHashMap<>();
            originalValues.put("sourceType", dto.getSourceType());
            originalValues.put("sourceCode", dto.getSourceCode());
            originalValues.put("targetType", dto.getTargetType());
            originalValues.put("targetCode", dto.getTargetCode());
            originalValues.put("targetItemCode", dto.getTargetItemCode());
            originalValues.put("unit", dto.getUnit());
            originalValues.put("baseUnit", dto.getBaseUnit());

            dto.setSourceType(normalizeNullableText(dto.getSourceType()));
            dto.setSourceCode(normalizeNullableText(dto.getSourceCode()));
            dto.setTargetType(normalizeNullableText(dto.getTargetType()));
            dto.setTargetCode(normalizeNullableText(dto.getTargetCode()));
            dto.setTargetItemCode(normalizeNullableText(dto.getTargetItemCode()));
            dto.setUnit(normalizeNullableText(dto.getUnit()));
            dto.setBaseUnit(normalizeNullableText(dto.getBaseUnit()));

            Map<String, String> normalizedValues = new LinkedHashMap<>();
            normalizedValues.put("sourceType", dto.getSourceType());
            normalizedValues.put("sourceCode", dto.getSourceCode());
            normalizedValues.put("targetType", dto.getTargetType());
            normalizedValues.put("targetCode", dto.getTargetCode());
            normalizedValues.put("targetItemCode", dto.getTargetItemCode());
            normalizedValues.put("unit", dto.getUnit());
            normalizedValues.put("baseUnit", dto.getBaseUnit());

            List<String> changes = originalValues.entrySet().stream()
                    .filter(entry -> !Objects.equals(entry.getValue(), normalizedValues.get(entry.getKey())))
                    .map(entry -> entry.getKey()
                            + "=[" + toVisibleLogValue(entry.getValue())
                            + " -> " + toVisibleLogValue(normalizedValues.get(entry.getKey())) + "]")
                    .toList();

            if (!changes.isEmpty()) {
                sanitizedRecords++;
                log.warn(
                        "Normalized RefUsage SDK input: sourceTransId={}, targetTransId={}, changes={}",
                        dto.getSourceTransId(),
                        dto.getTargetTransId(),
                        changes
                );
            }
        }

        if (sanitizedRecords > 0) {
            log.warn("Removed NUL characters from {} RefUsage request record(s)", sanitizedRecords);
        }
    }

    static String normalizeNullableText(String value) {
        if (value == null) {
            return null;
        }

        String sanitized = value.indexOf('\0') < 0
                ? value
                : value.replace("\0", "");

        return StringUtils.hasText(sanitized) ? sanitized : null;
    }

    static String toVisibleLogValue(String value) {
        if (value == null) {
            return "<null>";
        }

        StringBuilder visible = new StringBuilder();
        value.codePoints().forEach(codePoint -> {
            if (Character.isISOControl(codePoint)) {
                visible.append(String.format("\\u%04X", codePoint));
            } else {
                visible.appendCodePoint(codePoint);
            }
        });
        return '"' + visible.toString() + '"';
    }

    private ItemMaps loadTargetItems(RequestContext context, List<RefUsagePoDTO> DTOs) {
        Set<Long> targetItemIds =
                DTOs.stream()
                        .map(RefUsagePoDTO::getTargetItemId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());

        Set<String> targetItemCodes =
                DTOs.stream()
                        .map(RefUsagePoDTO::getTargetItemCode)
                        .filter(StringUtils::hasText)
                        .collect(Collectors.toSet());

        Map<Long, ItemDTO> itemById = ObjectUtils.isEmpty(targetItemIds) ? Map.of()
                : com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        mdCatalog.itemsWithExchangesByIds(context, targetItemIds));

        Map<String, ItemDTO> itemByCode = ObjectUtils.isEmpty(targetItemCodes) ? Map.of()
                : com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        mdCatalog.itemsWithExchangesByCodes(context, targetItemCodes));

        return new ItemMaps(itemById, itemByCode);
    }

    private ItemDTO resolveTargetItem(RefUsagePoDTO dto, ItemMaps itemMaps) {
        if (ObjectUtils.isNotEmpty(dto.getTargetItemId())) {
            ItemDTO item = itemMaps.itemById.get(dto.getTargetItemId());
            if (ObjectUtils.isEmpty(item)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item_with_id, String.valueOf(dto.getTargetItemId()));
            }
            return item;
        }

        if (StringUtils.hasText(dto.getTargetItemCode())) {
            ItemDTO item = itemMaps.itemByCode.get(dto.getTargetItemCode());
            if (ObjectUtils.isEmpty(item)) {
                throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_found_item_with_code, dto.getTargetItemCode());
            }
            return item;
        }

        throw new BusinessException(ApplicationConstants.ValidationCode.ref_usage_validate_not_blank_target_item);
    }

}
