package com.xdp.po.provider.stavian;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.contract.sdk.dto.ContractItemRemainingDTO;
import com.xdp.contract.sdk.dto.ContractItemUsageRequestDTO;
import com.xdp.contract.sdk.shared.ContractSharedService;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.provider.IPoTransactionExtension;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.stavian.dto.request.StaPoTransactionExtRequest;
import com.xdp.po.stavian.model.StaPoTransactionExt;
import com.xdp.po.stavian.service.StaPoTransactionExtService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_so.sdk.api.SharedRefUsageSoAPI;
import com.xdp.scm_so.sdk.api.SharedSoTransactionAPI;
import com.xdp.scm_so.sdk.dto.RefUsageSoDTO;
import com.xdp.scm_so.sdk.dto.SoTransactionDTO;
import com.xdp.scm_so.sdk.request.SoTransactionRefPOSearch;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Nhân bản {@link StavianPoHeaderExtension} nhưng theo từng dòng PO (override riêng dòng:
 * điểm xuất/nhận, phiên bản/điều khoản thương mại — SPEC popup "Thông tin bổ sung", FE
 * PoGoodsExtraInfoModal.js gửi qua PoTransactionDTO.extData).
 *
 * <p>TASK-007946 (Task 8) — bổ sung validate/ghi-huỷ ledger cho "Cam kết mua" (Hợp đồng, qua
 * {@link ContractSharedService}) và "Đơn bán hàng" (SO, qua {@link SharedSoTransactionAPI}/
 * {@link SharedRefUsageSoAPI}) — dùng 2 hook BATCH mới ({@link #validateBatch}/{@link #afterSaveBatch})
 * vì cần cộng dồn SL qua NHIỀU dòng PO cùng gắn 1 hợp đồng/SO trong CÙNG payload, khác {@link #validate}/
 * {@link #afterSave} vốn chạy độc lập từng dòng (giữ nguyên cho phần điểm xuất/nhận/incoterm cũ).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StavianPoTransactionExtension implements IPoTransactionExtension {

    final StaPoTransactionExtService staPoTransactionExtService;
    final ObjectMapper objectMapper;
    final ExecuteCrmMdService executeCrmMdService;
    final PoTransactionRepo poTransactionRepo;
    final SharedSoTransactionAPI sharedSoTransactionAPI;
    final SharedRefUsageSoAPI sharedRefUsageSoAPI;
    final ContractSharedService contractSharedService;

    private static final String BUSINESS_TYPE_PO = "PO";
    private static final String BUSINESS_TYPE_SO = "SO";

    /**
     * TASK-007946 (Task 8) — snapshot state CŨ (SL + link cũ, đọc TRƯỚC khi Core ghi đè), truyền từ
     * {@link #validateBatch} sang {@link #afterSaveBatch} trong CÙNG 1 request. ThreadLocal an toàn
     * vì persistAll() chạy đồng bộ, 1 thread cho toàn bộ vòng đời 1 request lưu PO — KHÔNG dùng để
     * lưu state lâu dài, luôn dọn ở finally của afterSaveBatch().
     */
    private final ThreadLocal<Map<Long, LineSnapshot>> snapshotHolder = new ThreadLocal<>();

    private record LineSnapshot(
            BigDecimal quantity, String unit, Long itemId, String itemName, String headerCode,
            Long commitmentContractItemId, Long commitmentContractId, Long salesOrderTransactionId
    ) {
        private static final LineSnapshot EMPTY = new LineSnapshot(null, null, null, null, null, null, null, null);
    }

    @Override
    public String getModuleCode() {
        return "STAVIAN";
    }

    @Override
    public void validate(RequestContext context, Long poTransactionId, Map<String, Object> extData) {
        Long versionId = toLong(extData.get("incotermVersionId"));
        Long termId    = toLong(extData.get("incotermTermId"));
        if (termId != null && versionId == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_version_required);
        }
        if (termId != null && !isTermBelongToVersion(context, termId, versionId)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_term_invalid_version);
        }
    }

    private boolean isTermBelongToVersion(RequestContext context, Long termId, Long versionId) {
        List<Map<String, Object>> terms = executeCrmMdService.getIncotermTermsByVersion(context, versionId);
        if (terms.isEmpty()) {
            // MDM chưa sẵn sàng — skip validate để không block PO create
            return true;
        }
        return terms.stream()
                .anyMatch(t -> termId.equals(toLong(t.get("id"))));
    }

    @Override
    public void afterSave(RequestContext context, Long poTransactionId, Map<String, Object> extData) {
        if (extData == null || extData.isEmpty()) return;
        StaPoTransactionExtRequest req = objectMapper.convertValue(extData, StaPoTransactionExtRequest.class);
        req.setPoTransactionId(poTransactionId);
        staPoTransactionExtService.upsert(context, poTransactionId, req);
    }

    @Override
    public Map<String, Object> loadExtraFields(RequestContext context, Long poTransactionId) {
        return staPoTransactionExtService.findExtraFieldsAsMap(context, poTransactionId);
    }

    // ===================== TASK-007946 (Task 8) — Cam kết mua / Đơn bán hàng =====================

    @Override
    public void validateBatch(RequestContext context, List<PoTransactionDTO> transactionDTOs, Set<Long> deleteIds) {
        // 1) Chụp snapshot state CŨ TRƯỚC khi Core ghi đè — dùng ở afterSaveBatch() để biết link/SL
        // cũ cần huỷ (kể cả dòng bị xoá hẳn, vì lúc afterSaveBatch chạy thì Core đã xoá xong rồi).
        snapshotHolder.set(buildOldSnapshot(context, transactionDTOs, deleteIds));

        if (ObjectUtils.isEmpty(transactionDTOs)) {
            return;
        }
        validateContractCommitment(context, transactionDTOs);
        validateSalesOrderRemaining(context, transactionDTOs);
    }

    @Override
    public void afterSaveBatch(RequestContext context, List<PoTransactionDTO> transactionDTOs, Set<Long> deleteIds) {
        Map<Long, LineSnapshot> snapshot = snapshotHolder.get();
        try {
            if (snapshot == null) snapshot = Map.of();

            if (ObjectUtils.isNotEmpty(transactionDTOs)) {
                for (PoTransactionDTO t : transactionDTOs) {
                    processLineLedger(context, t, snapshot.getOrDefault(t.getId(), LineSnapshot.EMPTY));
                }
            }

            if (ObjectUtils.isNotEmpty(deleteIds)) {
                for (Long deletedId : deleteIds) {
                    LineSnapshot old = snapshot.get(deletedId);
                    if (old == null) continue;
                    cancelOldLinks(context, deletedId, old);
                }
            }
        } finally {
            snapshotHolder.remove();
        }
    }

    private Map<Long, LineSnapshot> buildOldSnapshot(RequestContext context, List<PoTransactionDTO> transactionDTOs, Set<Long> deleteIds) {
        Set<Long> allIds = new HashSet<>();
        if (ObjectUtils.isNotEmpty(transactionDTOs)) {
            transactionDTOs.forEach(t -> { if (t.getId() != null) allIds.add(t.getId()); });
        }
        if (ObjectUtils.isNotEmpty(deleteIds)) {
            allIds.addAll(deleteIds);
        }
        if (allIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, PoTransaction> oldTransactionById = new HashMap<>();
        try (var stream = poTransactionRepo.findByCompanyIdAndIdIn(context.getCompanyId(), allIds)) {
            stream.forEach(t -> oldTransactionById.put(t.getId(), t));
        }

        Map<Long, StaPoTransactionExt> oldExtById = staPoTransactionExtService.findByPoTransactionIds(context, allIds)
                .stream()
                .collect(Collectors.toMap(StaPoTransactionExt::getPoTransactionId, e -> e, (a, b) -> b));

        Map<Long, LineSnapshot> result = new HashMap<>();
        for (Long id : allIds) {
            PoTransaction old = oldTransactionById.get(id);
            StaPoTransactionExt ext = oldExtById.get(id);
            result.put(id, new LineSnapshot(
                    old != null ? old.getQuantity() : null,
                    old != null ? old.getUnit() : null,
                    old != null ? old.getItemId() : null,
                    old != null ? old.getItemName() : null,
                    old != null ? old.getHeaderCode() : null,
                    ext != null ? ext.getCommitmentContractItemId() : null,
                    ext != null ? ext.getCommitmentContractId() : null,
                    ext != null ? ext.getSalesOrderTransactionId() : null
            ));
        }
        return result;
    }

    // --------------------- Validate cộng dồn ---------------------

    private void validateContractCommitment(RequestContext context, List<PoTransactionDTO> transactionDTOs) {
        Map<Long, List<PoTransactionDTO>> byContractItem = new LinkedHashMap<>();
        Map<Long, Long> contractIdByContractItemId = new HashMap<>();
        for (PoTransactionDTO t : transactionDTOs) {
            Long contractItemId = toLong(extVal(t, "commitmentContractItemId"));
            if (contractItemId == null) continue;
            byContractItem.computeIfAbsent(contractItemId, k -> new ArrayList<>()).add(t);
            Long contractId = toLong(extVal(t, "commitmentContractId"));
            if (contractId != null) contractIdByContractItemId.put(contractItemId, contractId);
        }
        if (byContractItem.isEmpty()) return;

        for (Map.Entry<Long, List<PoTransactionDTO>> entry : byContractItem.entrySet()) {
            Long contractItemId = entry.getKey();
            List<PoTransactionDTO> lines = entry.getValue();
            Long contractId = contractIdByContractItemId.get(contractItemId);
            if (contractId == null) {
                log.warn("---> StavianPoTransactionExtension.validateContractCommitment() thiếu commitmentContractId cho contractItemId={} — bỏ qua validate", contractItemId);
                continue;
            }

            BigDecimal requestedTotal = sumQuantity(lines);
            // ContractItem.itemId (contract-service) luu ID SO cua mat hang dang String (vd
            // "645251409839104"), KHONG PHAI ma SKU (itemCode) - da xac nhan qua test thuc te (FE
            // gui itemCode luon tra rong du dung NCC+hop dong). Phai dung String.valueOf(itemId).
            BigDecimal remaining = fetchContractRemaining(context, contractId, String.valueOf(lines.get(0).getItemId()), contractItemId);
            if (remaining == null) {
                continue;
            }
            if (requestedTotal.compareTo(remaining) > 0) {
                throw new BusinessException(ApplicationConstants.ValidationCode.stavian_po_over_contract_commitment, lines.get(0).getItemName());
            }
        }
    }

    private void validateSalesOrderRemaining(RequestContext context, List<PoTransactionDTO> transactionDTOs) {
        Map<Long, List<PoTransactionDTO>> bySoLine = new LinkedHashMap<>();
        for (PoTransactionDTO t : transactionDTOs) {
            Long soLineId = toLong(extVal(t, "salesOrderTransactionId"));
            if (soLineId == null) continue;
            bySoLine.computeIfAbsent(soLineId, k -> new ArrayList<>()).add(t);
        }
        if (bySoLine.isEmpty()) return;

        Set<Long> itemIds = bySoLine.values().stream()
                .flatMap(List::stream)
                .map(PoTransactionDTO::getItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, SoTransactionDTO> soLineById = fetchSoLinesByItemIds(context, itemIds);

        for (Map.Entry<Long, List<PoTransactionDTO>> entry : bySoLine.entrySet()) {
            Long soLineId = entry.getKey();
            List<PoTransactionDTO> lines = entry.getValue();
            SoTransactionDTO soLine = soLineById.get(soLineId);
            if (soLine == null) continue;

            BigDecimal requestedTotal = sumQuantity(lines);
            // SDK scm-so-sdk:4.1.3 - remainingQuantity nam trong remainingInfo (long), khong phai
            // field phang tren SoTransactionDTO - da sua bug (xem RemainingInfoDTO trong scm-so-sdk).
            BigDecimal remaining = soLine.getRemainingInfo() != null ? soLine.getRemainingInfo().getRemainingQuantity() : null;
            if (remaining == null) continue;
            if (requestedTotal.compareTo(remaining) > 0) {
                throw new BusinessException(ApplicationConstants.ValidationCode.stavian_po_over_sales_order_remaining, lines.get(0).getItemName());
            }
        }
    }

    private BigDecimal fetchContractRemaining(RequestContext context, Long contractId, String itemCode, Long contractItemId) {
        try {
            List<ContractItemRemainingDTO> rows = contractSharedService.getRemainingByContractAndItem(
                    context.getCompanyId(), context.getRequester(), contractId, itemCode);
            return rows.stream()
                    .filter(r -> contractItemId.equals(r.getContractItemId()))
                    .map(ContractItemRemainingDTO::getRemainingQuantity)
                    .findFirst()
                    .orElse(null);
        } catch (Exception e) {
            // Validate CHẶN over-commitment là mục đích chính của tính năng — gọi lỗi thì KHÔNG thể
            // xác nhận an toàn, nên chặn lưu thay vì bỏ qua (khác nhánh MDM-not-ready ở validate() cũ,
            // vốn chỉ validate tính hợp lệ dữ liệu, không phải giới hạn tồn kho/tài chính).
            log.error("---> StavianPoTransactionExtension.fetchContractRemaining() FAILED contractId={}, itemCode={}: {}", contractId, itemCode, e.getMessage(), e);
            throw new BusinessException("5512", "Không thể kiểm tra số lượng cam kết còn lại của hợp đồng, vui lòng thử lại");
        }
    }

    private Map<Long, SoTransactionDTO> fetchSoLinesByItemIds(RequestContext context, Set<Long> itemIds) {
        Map<Long, SoTransactionDTO> result = new HashMap<>();
        for (Long itemId : itemIds) {
            List<SoTransactionDTO> rows = fetchSoLinesByItemId(context, itemId);
            for (SoTransactionDTO row : rows) {
                result.put(row.getId(), row);
            }
        }
        return result;
    }

    private List<SoTransactionDTO> fetchSoLinesByItemId(RequestContext context, Long itemId) {
        try {
            SoTransactionRefPOSearch search = SoTransactionRefPOSearch.builder()
                    .itemId(itemId)
                    .remainingStock(false)
                    .status(-1)
                    .build();
            return sharedSoTransactionAPI.searchForRefPO(context, search);
        } catch (Exception e) {
            log.error("---> StavianPoTransactionExtension.fetchSoLinesByItemId() FAILED itemId={}: {}", itemId, e.getMessage(), e);
            throw new BusinessException("5513", "Không thể kiểm tra số lượng còn phải mua của đơn bán hàng, vui lòng thử lại");
        }
    }

    // --------------------- Ghi/huỷ ledger (afterSaveBatch) ---------------------

    private void processLineLedger(RequestContext context, PoTransactionDTO t, LineSnapshot old) {
        Long newContractItemId = toLong(extVal(t, "commitmentContractItemId"));
        Long newSoLineId = toLong(extVal(t, "salesOrderTransactionId"));

        // Contract: API ghi bên contract-service là CỘNG DỒN (delta), không phải SET như bên SO —
        // nên PHẢI huỷ theo SL CŨ trước (nếu dòng này TRƯỚC ĐÓ có gắn, dù cùng hay khác contractItemId,
        // kể cả khi chỉ đổi SL mà không đổi hợp đồng), rồi mới ghi lại theo SL MỚI.
        if (old.commitmentContractItemId() != null) {
            cancelContractUsage(context, old.commitmentContractItemId(), t.getId(), old.quantity());
        }
        if (newContractItemId != null) {
            saveContractUsage(context, newContractItemId, t.getId(), t.getQuantity());
        }

        // SO: API ghi bên scm-so-service là SET (ghi đè quantity), nhưng vẫn huỷ trước khi đổi SANG
        // dòng SO KHÁC để không để lại ledger "ma" ở dòng SO cũ.
        if (old.salesOrderTransactionId() != null && !old.salesOrderTransactionId().equals(newSoLineId)) {
            cancelSoUsage(context, old.salesOrderTransactionId(), t.getId(), old.headerCode(), old.itemId(), old.unit(), old.quantity());
        }
        if (newSoLineId != null) {
            saveSoUsage(context, newSoLineId, t.getId(), t.getHeaderCode(), t.getItemId(), t.getUnit(), t.getQuantity());
        }
    }

    private void cancelOldLinks(RequestContext context, Long poTransactionId, LineSnapshot old) {
        if (old.commitmentContractItemId() != null) {
            cancelContractUsage(context, old.commitmentContractItemId(), poTransactionId, old.quantity());
        }
        if (old.salesOrderTransactionId() != null) {
            cancelSoUsage(context, old.salesOrderTransactionId(), poTransactionId, old.headerCode(), old.itemId(), old.unit(), old.quantity());
        }
    }

    private void saveContractUsage(RequestContext context, Long contractItemId, Long poTransactionId, BigDecimal quantity) {
        if (contractItemId == null || quantity == null) return;
        try {
            contractSharedService.saveUsage(context.getCompanyId(), context.getRequester(),
                    ContractItemUsageRequestDTO.builder()
                            .contractItemId(contractItemId)
                            .poTransactionId(poTransactionId)
                            .quantity(quantity)
                            .build());
        } catch (Exception e) {
            // Ghi/huỷ ledger sau khi Core đã commit thành công — lỗi ở đây KHÔNG được làm crash cả
            // giao dịch PO đã lưu xong, chỉ log rõ để dev/BE có thể đối soát/chỉnh tay ledger sau.
            log.error("---> StavianPoTransactionExtension.saveContractUsage() FAILED contractItemId={}, poTransactionId={}: {}", contractItemId, poTransactionId, e.getMessage(), e);
        }
    }

    private void cancelContractUsage(RequestContext context, Long contractItemId, Long poTransactionId, BigDecimal quantity) {
        if (contractItemId == null || quantity == null) return;
        try {
            contractSharedService.cancelUsage(context.getCompanyId(), context.getRequester(),
                    ContractItemUsageRequestDTO.builder()
                            .contractItemId(contractItemId)
                            .poTransactionId(poTransactionId)
                            .quantity(quantity)
                            .build());
        } catch (Exception e) {
            log.error("---> StavianPoTransactionExtension.cancelContractUsage() FAILED contractItemId={}, poTransactionId={}: {}", contractItemId, poTransactionId, e.getMessage(), e);
        }
    }

    private void saveSoUsage(RequestContext context, Long soLineId, Long poTransactionId, String poHeaderCode, Long itemId, String unit, BigDecimal quantity) {
        if (soLineId == null || quantity == null) return;
        SoTransactionDTO soLine = resolveSoLine(context, itemId, soLineId);
        if (soLine == null) {
            log.error("---> StavianPoTransactionExtension.saveSoUsage() không tìm thấy dòng SO soLineId={}, itemId={}", soLineId, itemId);
            return;
        }
        try {
            sharedRefUsageSoAPI.processSaveOther(context, List.of(RefUsageSoDTO.builder()
                    .sourceType(BUSINESS_TYPE_SO)
                    .sourceCode(soLine.getHeaderCode())
                    .sourceTransId(soLineId)
                    .targetType(BUSINESS_TYPE_PO)
                    .targetCode(poHeaderCode)
                    .targetTransId(poTransactionId)
                    .targetItemId(itemId)
                    .quantity(quantity)
                    .unit(unit)
                    .build()));
        } catch (Exception e) {
            log.error("---> StavianPoTransactionExtension.saveSoUsage() FAILED soLineId={}, poTransactionId={}: {}", soLineId, poTransactionId, e.getMessage(), e);
        }
    }

    private void cancelSoUsage(RequestContext context, Long soLineId, Long poTransactionId, String poHeaderCode, Long itemId, String unit, BigDecimal quantity) {
        if (soLineId == null || quantity == null) return;
        SoTransactionDTO soLine = resolveSoLine(context, itemId, soLineId);
        if (soLine == null) {
            log.error("---> StavianPoTransactionExtension.cancelSoUsage() không tìm thấy dòng SO soLineId={}, itemId={}", soLineId, itemId);
            return;
        }
        try {
            sharedRefUsageSoAPI.processCancelOther(context, List.of(RefUsageSoDTO.builder()
                    .sourceType(BUSINESS_TYPE_SO)
                    .sourceCode(soLine.getHeaderCode())
                    .sourceTransId(soLineId)
                    .targetType(BUSINESS_TYPE_PO)
                    .targetCode(poHeaderCode)
                    .targetTransId(poTransactionId)
                    .targetItemId(itemId)
                    .quantity(quantity)
                    .unit(unit)
                    .build()));
        } catch (Exception e) {
            log.error("---> StavianPoTransactionExtension.cancelSoUsage() FAILED soLineId={}, poTransactionId={}: {}", soLineId, poTransactionId, e.getMessage(), e);
        }
    }

    private SoTransactionDTO resolveSoLine(RequestContext context, Long itemId, Long soLineId) {
        if (itemId == null || soLineId == null) return null;
        try {
            List<SoTransactionDTO> rows = fetchSoLinesByItemId(context, itemId);
            return rows.stream().filter(r -> soLineId.equals(r.getId())).findFirst().orElse(null);
        } catch (Exception e) {
            log.error("---> StavianPoTransactionExtension.resolveSoLine() FAILED itemId={}, soLineId={}: {}", itemId, soLineId, e.getMessage(), e);
            return null;
        }
    }

    // --------------------- Helpers ---------------------

    private BigDecimal sumQuantity(List<PoTransactionDTO> lines) {
        return lines.stream()
                .map(PoTransactionDTO::getQuantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Object extVal(PoTransactionDTO t, String key) {
        Map<String, Object> extData = t.getExtData();
        return extData != null ? extData.get(key) : null;
    }

    private Long toLong(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.longValue();
        return null;
    }
}
