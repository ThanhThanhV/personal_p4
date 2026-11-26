package com.xdp.po.migrate.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.MessageContext;
import com.xdp.po.dto.GrHeaderDTO;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.integration.InvRefClient;
import com.xdp.po.migrate.dto.GrRollbackRequest;
import com.xdp.po.migrate.policy.MigrationTenantScope;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.RefUsage;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.RefUsageRepo;
import com.xdp.po.service.GrHeaderService;
import com.xdp.po.service.support.SupportService;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;

/**
 * Thu hồi GR-PO chưa tồn tại trong Kho, giữ ID và dữ liệu đầu vào để người dùng sửa/gửi duyệt lại.
 *
 * <p>Preflight cả batch trước mọi tác động MD/FM/workflow. Transaction PO chỉ bảo vệ dữ liệu cục bộ;
 * mã MD đã cấp và FM đã xóa không tự hoàn tác khi PO lỗi. Cần dừng writer/consumer trong cửa sổ migration.
 * Lỗi hủy workflow được cô lập bằng REQUIRES_NEW; các lỗi khác chặn thao tác.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GrRollbackMigrationService {
    private static final int MAX_CODES = 200;
    private static final int MAX_CODE_ATTEMPTS = 50;
    private final GrHeaderRepo headers;
    private final GrTransactionRepo transactions;
    private final RefUsageRepo usages;
    private final PoHeaderRepo purchaseOrders;
    private final GrHeaderService grService;
    private final SupportService support;
    private final InvRefClient inventory;
    private final FmHandlerRegistry finance;
    private final GrMigrationWorkflowCancellation workflow;
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final MigrationTenantScope tenantScope;

    /**
     * Kiểm tra tenant/connection trước SQL đầu tiên; chỉ giải phóng usage PO→GR đúng snapshot lưu trên DB.
     *
     * @param context CID và người thao tác, thống nhất với tenant đã bind ở controller
     * @param request mã GR cũ; check null/true chỉ preflight, false mới cấp mã và ghi
     * @return kết quả kiểm tra hoặc mapping mã cũ/mới cùng cảnh báo workflow
     */
    @Transactional(rollbackFor = Exception.class, timeout = 120)
    public Map<String, Object> rollback(RequestContext context, GrRollbackRequest request) {
        // Kiểm tra đầu vào trước khi unbox CID và trước khi chạm datasource.
        if (context == null || context.getCompanyId() == null || context.getCompanyId() <= 0 || request == null
                || request.getCodes() == null || request.getCodes().isEmpty() ||
                request.getCodes().size() > MAX_CODES) {
            throw new BusinessException(message("migration.gr.scope_invalid"));
        }
        Set<String> codes = new LinkedHashSet<>();
        for (String code : request.getCodes()) {
            if (code == null || code.isBlank() || code.trim().length() > 50) {
                throw new BusinessException(message("migration.gr.code_invalid"));
            }
            codes.add(code.trim());
        }
        tenantScope.assertConnection(context.getCompanyId(), jdbc);
        // Migration ít chạy: NOWAIT tránh treo khi writer/usage đang xử lý, khóa cả khoảng trống mã mới.
        jdbc.execute("LOCK TABLE scm_po_service.gr_header, scm_po_service.gr_transaction, "
                + "scm_po_service.ref_usage, scm_po_service.po_header, scm_po_service.po_transaction "
                + "IN SHARE ROW EXCLUSIVE MODE NOWAIT");
        List<GrHeader> selected;
        try (Stream<GrHeader> stream = headers.findByCompanyIdAndCodeIn(context.getCompanyId(), codes)) {
            selected = stream.sorted(Comparator.comparing(GrHeader::getId)).toList();
        }
        Set<String> found = selected.stream().map(GrHeader::getCode).collect(Collectors.toSet());
        if (selected.size() != codes.size() || !found.equals(codes)) {
            throw new BusinessException(message("migration.gr.not_found", codes));
        }
        for (GrHeader header : selected) {
            if (!Objects.equals(header.getStatus(), STATUS_APPROVED)
                    || !BusinessType.GR_PO.getValue().equals(header.getTransType())) {
                throw new BusinessException(message("migration.gr.status_invalid", header.getCode()));
            }
        }
        Set<Long> headerIds = selected.stream().map(GrHeader::getId).collect(Collectors.toSet());
        Map<Long, String> oldHeaderCodes =
                selected.stream().collect(Collectors.toMap(GrHeader::getId, GrHeader::getCode));
        // selected đã khớp đủ codes nên headerIds luôn có phần tử, query không sinh IN ().
        List<GrTransaction> lines = transactions.findByCompanyIdAndHeaderIdIn(context.getCompanyId(), headerIds);
        if (lines.stream().anyMatch(t -> t.getHeaderCode() != null && !t.getHeaderCode().isBlank()
                && !Objects.equals(oldHeaderCodes.get(t.getHeaderId()), t.getHeaderCode()))) {
            throw new BusinessException(message("migration.gr.header_mismatch"));
        }
        Map<Long, GrTransaction> lineMap = lines.stream().collect(Collectors.toMap(GrTransaction::getId, t -> t));
        // Nếu không có dòng, -1 là ID giả không thể khớp ID nghiệp vụ dương. Vẫn kiểm theo codes.
        // Không dùng :ids IS NULL cho collection vì PostgreSQL có thể không suy ra kiểu tham số.
        Set<Long> lineIds = lineMap.isEmpty() ? Set.of(-1L) : lineMap.keySet();
        List<RefUsage> references = usages.migrationGrUsages(context.getCompanyId(), codes, lineIds);
        for (RefUsage usage : references) {
            GrTransaction target = lineMap.get(usage.getTargetTransId());
            // Chỉ được gỡ PO->GR đúng dòng. Mọi usage chiều đi (đặc biệt invoice) đều chặn, kể cả lượng 0.
            if (!BusinessType.PO.getValue().equals(usage.getSourceType())
                    || !BusinessType.GR.getValue().equals(usage.getTargetType()) || target == null
                    || !Objects.equals(oldHeaderCodes.get(target.getHeaderId()), usage.getTargetCode())
                    || !Objects.equals(target.getRefId(), usage.getSourceTransId())
                    || !Objects.equals(target.getRefHeaderCode(), usage.getSourceCode())) {
                throw new BusinessException(
                        message("migration.gr.reference_exists", usage.getSourceCode(), usage.getTargetType(),
                                usage.getTargetCode()));
            }
        }
        // Kiểm cả chứng từ nháp chưa có usage. Hai collection đều không rỗng nhờ các bước ở trên.
        // ref_code/ref_id NULL tự không khớp IN, không cần điều kiện IS NULL mở rộng phạm vi.
        Integer dependent = namedJdbc.queryForObject("""
                SELECT (SELECT count(*) FROM scm_po_service.gr_transaction
                        WHERE company_id=:cid AND (ref_header_code IN (:codes) OR ref_id IN (:ids)))
                     + (SELECT count(*) FROM scm_po_service.gr_header WHERE company_id=:cid AND ref_code IN (:codes))
                """, Map.of("cid", context.getCompanyId(), "codes", codes, "ids", lineIds), Integer.class);
        if (dependent != null && dependent > 0) {
            throw new BusinessException(message("migration.gr.dependent", codes));
        }
        Set<String> existing = inventory.findExistingInvCodes(context.getCompanyId(), codes);
        if (!existing.isEmpty()) {
            throw new BusinessException(message("migration.gr.inventory_exists", existing));
        }
        if (!Boolean.FALSE.equals(request.getCheck())) {
            // Dừng trước MD/FM/workflow để check không tiêu thụ số hoặc có side effect liên service.
            return Map.of("checkOnly", true, "applied", false, "codes", codes);
        }

        // MD giữ bộ đếm. Không tự tăng hậu tố trong PO vì sẽ va chạm với mã MD cấp sau này.
        Map<Long, String> newHeaders = new HashMap<>();
        Map<Long, String> newLines = new HashMap<>();
        Set<String> reserved = new HashSet<>(codes);
        for (GrHeader header : selected) {
            String next = nextHeaderCode(context, header, reserved);
            newHeaders.put(header.getId(), next);
            GrHeader renamed = GrHeader.builder().code(next).build();
            for (GrTransaction line : lines.stream().filter(t -> t.getHeaderId().equals(header.getId())).toList()) {
                newLines.put(line.getId(), nextLineCode(context, renamed, reserved));
            }
        }
        List<Map<String, Object>> changes = new ArrayList<>();
        List<String> workflowWarnings = new ArrayList<>();
        // Xóa FM bằng mã CŨ trước khi đổi mã. Lỗi FM không được bỏ qua.
        for (GrHeader header : selected) {
            finance.deleteForMigration(context, BusinessType.GR.getValue(), header.getId());
        }
        for (GrHeader header : selected) {
            try {
                workflow.cancel(context, header.getId());
            } catch (Exception failure) {
                log.warn("GR migration workflow cancel failed; companyId={} oldCode={}", context.getCompanyId(),
                        header.getCode(), failure);
                workflowWarnings.add(header.getCode());
            }
        }
        int reopened = purchaseOrders.updatePoHeaderOrderStatusOpenByGrCode(context.getCompanyId(), codes);
        // Gỡ đúng snapshot đang lưu, không quy đổi lại với cấu hình UOM có thể đã thay đổi.
        for (RefUsage usage : references) {
            usage.setQuantity(BigDecimal.ZERO);
            usage.setBaseQuantity(BigDecimal.ZERO);
            usage.setStatus(ENTITY_INACTIVE);
            usage.setUpdateBy(context.getRequester());
            usage.setModifiedDate(context.getRequestTime());
        }
        usages.saveAll(references);
        for (GrTransaction line : lines) {
            line.setCode(newLines.get(line.getId()));
            line.setHeaderCode(newHeaders.get(line.getHeaderId()));
            if (!Objects.equals(line.getStatus(), ENTITY_INACTIVE) &&
                    !Objects.equals(line.getStatus(), STATUS_CANCELLED)) {
                // Dòng đã vô hiệu không được hồi sinh khi người dùng mở lại phiếu.
                line.setStatus(STATUS_NEW);
            }
            line.setUpdateBy(context.getRequester());
            line.setModifiedDate(context.getRequestTime());
        }
        transactions.saveAll(lines);
        for (GrHeader header : selected) {
            String old = header.getCode();
            String next = newHeaders.get(header.getId());
            header.setCode(next);
            header.changeStatus(context, STATUS_NEW);
            header.setRequestStatus(BusinessStatus.OPEN.getValue());
            header.setCloseDate(null);
            header.setInventorySynced(false);
            changes.add(Map.of("id", header.getId(), "oldCode", old, "newCode", next));
            log.info("GR migration renamed; companyId={} headerId={} oldCode={} newCode={}", context.getCompanyId(),
                    header.getId(), old, next);
        }
        headers.saveAll(selected);
        return Map.of("checkOnly", false, "applied", true, "changes", changes,
                "workflowCancelWarnings", workflowWarnings, "reopenedPoCount", reopened);
    }

    /**
     * MD sở hữu bộ đếm; không tự cộng hậu tố khiến lần tạo sau bị trùng mã.
     */
    private String nextHeaderCode(RequestContext context, GrHeader header, Set<String> reserved) {
        GrHeaderDTO dto =
                GrHeaderDTO.builder().transType(header.getTransType()).transDate(header.getTransDate()).build();
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = grService.generateCode(context, dto);
            if (available(context, code, reserved) &&
                    inventory.findExistingInvCodes(context.getCompanyId(), Set.of(code)).isEmpty()) {
                reserved.add(code);
                return code;
            }
        }
        throw new BusinessException(message("migration.gr.header_code_unavailable"));
    }

    private String nextLineCode(RequestContext context, GrHeader header, Set<String> reserved) {
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = support.generateCode(context, EntityType.gr_transaction,
                    Map.of(GenCodeType.GR_HEADER.getValue(), header.getCode()));
            if (available(context, code, reserved)) {
                reserved.add(code);
                return code;
            }
        }
        throw new BusinessException(message("migration.gr.line_code_unavailable"));
    }

    private boolean available(RequestContext context, String code, Set<String> reserved) {
        if (code == null || code.isBlank() || code.length() > 50 || reserved.contains(code)) {
            return false;
        }
        Integer count = jdbc.queryForObject("""
                SELECT (SELECT count(*) FROM scm_po_service.gr_header WHERE company_id=? AND code=?)
                     + (SELECT count(*) FROM scm_po_service.gr_transaction WHERE company_id=? AND code=?)
                """, Integer.class, context.getCompanyId(), code, context.getCompanyId(), code);
        return count != null && count == 0;
    }

    private static String message(String key, Object... args) {
        return MessageContext.getMessage(key, args);
    }
}
