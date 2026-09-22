package com.xdp.po.provider.stavian;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.contract.sdk.dto.ContractItemRemainingDTO;
import com.xdp.contract.sdk.dto.ContractItemUsageRequestDTO;
import com.xdp.contract.sdk.shared.ContractSharedService;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.dto.PoTransactionDTO;
import com.xdp.po.dto.external.SoTransactionRefPODTO;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.provider.IPoTransactionExtension;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.external.ExecuteSoV3Service;
import com.xdp.po.stavian.dto.request.StaPoTransactionExtRequest;
import com.xdp.po.stavian.model.StaPoTransactionExt;
import com.xdp.po.stavian.model.StaPoTypeFieldConfig;
import com.xdp.po.stavian.service.StaPoTransactionExtService;
import com.xdp.po.stavian.service.StaPoTypeFieldConfigService;
import com.xdp.po.utils.ApplicationConstants;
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
 * {@link ContractSharedService}) và "Đơn bán hàng" (SO, qua {@link ExecuteSoV3Service} — gọi REST
 * thuần sang so-service-v3, KHÔNG qua SDK, theo yêu cầu lead: Task 6 gốc port từ scm-so-service
 * sang so-service-v3) — dùng 2 hook BATCH mới ({@link #validateBatch}/{@link #afterSaveBatch}) vì
 * cần cộng dồn SL qua NHIỀU dòng PO cùng gắn 1 hợp đồng/SO trong CÙNG payload, khác {@link #validate}/
 * {@link #afterSave} vốn chạy độc lập từng dòng (giữ nguyên cho phần điểm xuất/nhận/incoterm cũ).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StavianPoTransactionExtension implements IPoTransactionExtension {

    final StaPoTransactionExtService staPoTransactionExtService;
    final StaPoTypeFieldConfigService staPoTypeFieldConfigService;
    final ObjectMapper objectMapper;
    final ExecuteCrmMdService executeCrmMdService;
    final PoTransactionRepo poTransactionRepo;
    final ExecuteSoV3Service executeSoV3Service;
    final ContractSharedService contractSharedService;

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
    public void validate(RequestContext context, Long poTransactionId, String poType, Map<String, Object> extData) {
        Long versionId = toLong(extData.get("incotermVersionId"));
        Long termId    = toLong(extData.get("incotermTermId"));
        if (termId != null && versionId == null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_version_required);
        }
        if (termId != null && !isTermBelongToVersion(context, termId, versionId)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_incoterm_term_invalid_version);
        }

        // Field bắt buộc theo PO type, vd ZPO2 -> incoterm/originPoint/destinationPoint
        StaPoTypeFieldConfig missingField = staPoTypeFieldConfigService.findFirstMissingRequiredField(
                context, poType, StaPoTypeFieldConfig.FieldScope.ITEM, extData);
        if (missingField != null) {
            throw new BusinessException(ApplicationConstants.ValidationCode.stavian_required_field_missing,
                    missingField.getFieldName());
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
            // BUG DA SUA: remaining tra ve tu API da BAO GOM ca phan chinh cac dong dang sua nay dang
            // giu tu truoc (ledger chua duoc huy - viec do chi xay ra sau o afterSaveBatch). Neu khong
            // cong lai, GIAM SL 1 dong da gan san van bi bao "vuot muc" sai (100->1 van fail vi remaining
            // da tru san 100 tu chinh no). Cong lai dung phan SL CU cac dong trong nhom nay dang giu
            // TREN CHINH contractItemId nay (dong doi sang hop dong khac thi phan cu KHONG duoc cong,
            // vi no se bi huy o hop dong CU, khong lien quan remaining cua hop dong MOI nay).
            BigDecimal ownOldUsage = sumOldQuantityForContractItem(lines, contractItemId);
            BigDecimal effectiveRemaining = remaining.add(ownOldUsage);
            if (requestedTotal.compareTo(effectiveRemaining) > 0) {
                throw new BusinessException(ApplicationConstants.ValidationCode.stavian_po_over_contract_commitment, lines.get(0).getItemName());
            }
        }
    }

    private BigDecimal sumOldQuantityForContractItem(List<PoTransactionDTO> lines, Long contractItemId) {
        Map<Long, LineSnapshot> snapshot = snapshotHolder.get();
        if (snapshot == null) return BigDecimal.ZERO;
        return lines.stream()
                .map(t -> snapshot.getOrDefault(t.getId(), LineSnapshot.EMPTY))
                .filter(old -> contractItemId.equals(old.commitmentContractItemId()))
                .map(LineSnapshot::quantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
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

        Map<Long, SoTransactionRefPODTO> soLineById = fetchSoLinesByItemIds(context, itemIds);

        for (Map.Entry<Long, List<PoTransactionDTO>> entry : bySoLine.entrySet()) {
            Long soLineId = entry.getKey();
            List<PoTransactionDTO> lines = entry.getValue();
            SoTransactionRefPODTO soLine = soLineById.get(soLineId);
            if (soLine == null) continue;

            BigDecimal requestedTotal = sumQuantity(lines);
            // so-service-v3: remainingQuantity la field PHANG (khong long trong remainingInfo nhu
            // scm-so-sdk cu).
            BigDecimal remaining = soLine.getRemainingQuantity();
            if (remaining == null) continue;
            // BUG DA SUA — xem giai thich chi tiet o validateContractCommitment(): remaining tu API
            // da tru san phan chinh cac dong dang sua dang giu tren SO nay, phai cong lai truoc khi
            // so sanh, neu khong SUA GIAM SL van bi bao vuot muc sai.
            BigDecimal ownOldUsage = sumOldQuantityForSoLine(lines, soLineId);
            BigDecimal effectiveRemaining = remaining.add(ownOldUsage);
            if (requestedTotal.compareTo(effectiveRemaining) > 0) {
                throw new BusinessException(ApplicationConstants.ValidationCode.stavian_po_over_sales_order_remaining, lines.get(0).getItemName());
            }
        }
    }

    private BigDecimal sumOldQuantityForSoLine(List<PoTransactionDTO> lines, Long soLineId) {
        Map<Long, LineSnapshot> snapshot = snapshotHolder.get();
        if (snapshot == null) return BigDecimal.ZERO;
        return lines.stream()
                .map(t -> snapshot.getOrDefault(t.getId(), LineSnapshot.EMPTY))
                .filter(old -> soLineId.equals(old.salesOrderTransactionId()))
                .map(LineSnapshot::quantity)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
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

    private Map<Long, SoTransactionRefPODTO> fetchSoLinesByItemIds(RequestContext context, Set<Long> itemIds) {
        Map<Long, SoTransactionRefPODTO> result = new HashMap<>();
        for (Long itemId : itemIds) {
            List<SoTransactionRefPODTO> rows = fetchSoLinesByItemId(context, itemId);
            for (SoTransactionRefPODTO row : rows) {
                result.put(row.getId(), row);
            }
        }
        return result;
    }

    private List<SoTransactionRefPODTO> fetchSoLinesByItemId(RequestContext context, Long itemId) {
        try {
            return executeSoV3Service.searchForRefPO(context, itemId);
        } catch (Exception e) {
            log.error("---> StavianPoTransactionExtension.fetchSoLinesByItemId() FAILED itemId={}: {}", itemId, e.getMessage(), e);
            throw new BusinessException("5513", "Không thể kiểm tra số lượng còn phải mua của đơn bán hàng, vui lòng thử lại");
        }
    }

    // --------------------- Ghi/huỷ ledger (afterSaveBatch) ---------------------

    private void processLineLedger(RequestContext context, PoTransactionDTO t, LineSnapshot old) {
        Long newContractItemId = toLong(extVal(t, "commitmentContractItemId"));
        Long newSoLineId = toLong(extVal(t, "salesOrderTransactionId"));

        // Contract: API ghi bên contract-service là CỘNG DỒN (delta) — PHẢI huỷ theo SL CŨ trước
        // (nếu dòng này TRƯỚC ĐÓ có gắn, dù cùng hay khác contractItemId, kể cả khi chỉ đổi SL mà
        // không đổi hợp đồng), rồi mới ghi lại theo SL MỚI. SO bên dưới (so-service-v3) áp dụng ĐÚNG
        // pattern y hệt (cũng cộng dồn) — không còn khác nhau như giả định ban đầu lúc port Task 6.
        if (old.commitmentContractItemId() != null) {
            cancelContractUsage(context, old.commitmentContractItemId(), t.getId(), old.quantity());
        }
        if (newContractItemId != null) {
            saveContractUsage(context, newContractItemId, t.getId(), t.getQuantity());
        }

        // BUG DA SUA (TASK-007946): SO da PORT sang so-service-v3 — ledger o do la CONG DON (delta,
        // xem SoTransactionUsageService.processInternal), KHONG con la SET (ghi de) nhu
        // scm-so-service cu nua. Phai ap dung DUNG pattern nhu Contract o tren: huy SL CU truoc NEU
        // dong nay TRUOC DO co gan (du cung hay khac soLineId), roi moi ghi SL MOI — neu chi huy khi
        // DOI SANG SO khac (nhu code cu gia dinh SET) thi SUA SL (giu nguyen SO) se bi CONG DON sai
        // thay vi THAY THE, lam usedQuantity/remainingQuantity sai ngay ca khi GIAM SL.
        if (old.salesOrderTransactionId() != null) {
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

    // TASK-007946 — so-service-v3 chỉ cần soTransactionId + poTransactionId + quantity (SET theo
    // key (soTransactionId,'PO',poTransactionId), server tự cộng dồn) — khác RefUsageSoDTO cũ (SDK
    // scm-so-sdk) vốn cần đủ sourceCode/targetCode/unit... nên không cần resolveSoLine() nữa.
    private void saveSoUsage(RequestContext context, Long soLineId, Long poTransactionId, String poHeaderCode, Long itemId, String unit, BigDecimal quantity) {
        if (soLineId == null || quantity == null) return;
        try {
            executeSoV3Service.saveUsage(context, soLineId, poTransactionId, quantity);
        } catch (Exception e) {
            // Ghi/huỷ ledger sau khi Core đã commit thành công — lỗi ở đây KHÔNG được làm crash cả
            // giao dịch PO đã lưu xong, chỉ log rõ để dev/BE có thể đối soát/chỉnh tay ledger sau.
            log.error("---> StavianPoTransactionExtension.saveSoUsage() FAILED soLineId={}, poTransactionId={}: {}", soLineId, poTransactionId, e.getMessage(), e);
        }
    }

    private void cancelSoUsage(RequestContext context, Long soLineId, Long poTransactionId, String poHeaderCode, Long itemId, String unit, BigDecimal quantity) {
        if (soLineId == null || quantity == null) return;
        try {
            executeSoV3Service.cancelUsage(context, soLineId, poTransactionId, quantity);
        } catch (Exception e) {
            log.error("---> StavianPoTransactionExtension.cancelSoUsage() FAILED soLineId={}, poTransactionId={}: {}", soLineId, poTransactionId, e.getMessage(), e);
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
