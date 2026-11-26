package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import jakarta.persistence.EntityManager;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.repository.PoHeaderRepo;

import java.util.HashSet;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.po.dto.GrInventoryProgressDTO;
import com.xdp.po.integration.InvRefClient;
import com.xdp.po.repository.custom.GrHeaderCustomRepo;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.integration.fm.FmHandlerRegistry;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.LogSyncData;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.LogSyncDataRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ValidateUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Đối soát ngoài transaction DB; Redis watchdog tuần tự hóa các thao tác cùng GR.
 * Chỉ đọc/ghi DB trong transaction ngắn. Native CAS kiểm version/trạng thái gốc;
 * không giữ khóa dòng hay connection qua HTTP Kho, MD hoặc FM.
 */
@Service
@RequiredArgsConstructor
public class GrInventoryProgressService {
    public enum Progress {NONE, DRAFT, PENDING, PARTIAL, COMPLETE}

    public enum CloseState {NONE, WAITING, ERROR, CLOSED, REVIEW_REQUIRED}

    private static final String AUTO_STEP = "GR_INVENTORY_CLOSE";
    private static final String MANUAL_STEP = "GR_MANUAL_CLOSE";

    private final GrHeaderRepo headers;
    private final GrTransactionRepo transactions;
    private final InvRefClient inventory;
    private final MdPoCatalog catalog;
    private final ObjectProvider<FmHandlerRegistry> fm;
    private final LogSyncDataService logs;
    private final LogSyncDataRepo logRepo;
    private final RedisLockService locks;
    private final GrHeaderCustomRepo writer;
    private final PlatformTransactionManager transactionManager;
    private final PoHeaderRepo orders;
    private final EntityManager entityManager;

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void callback(RequestContext context, String code, boolean synced) {
        locks.executeInventoryProgress(context.getCompanyId(), code, () -> refreshCurrent(context, code, synced));
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public GrInventoryProgressDTO get(RequestContext context, String code) {
        GrInventoryProgressDTO local = localView(context, loadHeader(context, code));
        try {
            List<GrInventoryProgressDTO.Attempt> attempts = Stream.concat(local.attempts().stream(),
                            inventory.inventoryAttempts(context, code).stream())
                    .sorted(Comparator.comparing(GrInventoryProgressDTO.Attempt::time).reversed()).limit(20).toList();
            return new GrInventoryProgressDTO(code, local.inventoryProgress(), local.closeState(),
                    local.requestStatus(), attempts, null);
        } catch (RuntimeException failure) {
            return new GrInventoryProgressDTO(code, local.inventoryProgress(), local.closeState(),
                    local.requestStatus(), local.attempts(), failure.getMessage());
        }
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public GrInventoryProgressDTO refresh(RequestContext context, String code) {
        return locks.executeInventoryProgress(context.getCompanyId(), code, () -> refreshCurrent(context, code, null));
    }

    private GrInventoryProgressDTO refreshCurrent(RequestContext context, String code, Boolean synced) {
        GrHeader header = loadHeader(context, code);
        Long version = header.getVersion();
        String requestStatus = header.getRequestStatus();
        if (!ApplicationConstants.BusinessType.GR_PO.getValue().equals(header.getTransType())) {
            if (synced != null) {
                inTransaction(false, () -> headers.updateInventorySynced(context.getCompanyId(), code, synced));
            }
            return localView(context, loadHeader(context, code));
        }
        String step = "GR_INVENTORY_RECONCILE";
        boolean fmConfirmed = false;
        boolean closed = false;
        try {
            if (ApplicationConstants.STATUS_CANCELLED.equals(header.getStatus())
                    || Integer.valueOf(ApplicationConstants.ENTITY_INACTIVE).equals(header.getStatus())) {
                header.setInventorySynced(false);
                header.setInventoryProgress(Progress.NONE.name());
                header.setInventoryCloseState((Boolean.TRUE.equals(header.getInventoryClosed())
                        ? CloseState.REVIEW_REQUIRED : CloseState.NONE).name());
            } else {
                List<GrTransaction> sources = loadSources(context, header.getId());
                List<GrInventoryProgressDTO.Line> snapshot = inventory.inventoryProgress(context, code);
                Map<Long, ItemDTO> items = loadItems(context, sources, snapshot);
                Progress progress = calculate(sources, snapshot, items);
                header.setInventoryProgress(progress.name());
                header.setInventorySynced(snapshot.stream().anyMatch(line ->
                        ApplicationConstants.STATUS_APPROVED.equals(line.status()) && line.quantity().signum() > 0));
                if (CloseState.REVIEW_REQUIRED.name().equals(header.getInventoryCloseState())
                        && !ApplicationConstants.BusinessStatus.CLOSE.getValue().equals(requestStatus)) {
                    // FM đã đóng nhưng lượng/phiếu thay đổi: giữ cảnh báo, không tự chốt lại.
                } else if (ApplicationConstants.BusinessStatus.CLOSE.getValue().equals(requestStatus)) {
                    if (Boolean.TRUE.equals(header.getInventoryClosed()) && progress != Progress.COMPLETE) {
                        header.setInventoryCloseState(CloseState.REVIEW_REQUIRED.name());
                        record(context, code, AUTO_STEP, new BusinessException(
                                ApplicationConstants.ValidationCode.gr_inventory_reversal_review));
                    }
                } else if (progress == Progress.COMPLETE) {
                    header.setInventoryCloseState(CloseState.WAITING.name());
                    if (ApplicationConstants.STATUS_APPROVED.equals(header.getStatus())) {
                        step = AUTO_STEP;
                        fm.getObject().closeDataStrict(context, ApplicationConstants.BusinessType.GR.getValue(), code);
                        fmConfirmed = true;
                        // Trong lúc FM xử lý, Kho có thể bị hủy/đảo. Kiểm lại trước điểm chốt GR.
                        List<GrInventoryProgressDTO.Line> latest = inventory.inventoryProgress(context, code);
                        Map<Long, ItemDTO> latestItems = loadItems(context, sources, latest);
                        Progress latestProgress = calculate(sources, latest, latestItems);
                        header.setInventoryProgress(latestProgress.name());
                        header.setInventorySynced(latest.stream().anyMatch(line ->
                                ApplicationConstants.STATUS_APPROVED.equals(line.status()) &&
                                        line.quantity().signum() > 0));
                        if (latestProgress != Progress.COMPLETE) {
                            throw new BusinessException(
                                    ApplicationConstants.ValidationCode.gr_inventory_progress_conflict);
                        }
                        header.updateRequestStatus(context);
                        header.setInventoryClosed(true);
                        header.setInventoryCloseState(CloseState.CLOSED.name());
                        closed = true;
                    }
                } else {
                    header.setInventoryCloseState(CloseState.NONE.name());
                    header.setRequestStatus((progress == Progress.PARTIAL
                            ? ApplicationConstants.BusinessStatus.PARTIAL :
                            ApplicationConstants.BusinessStatus.OPEN).getValue());
                }
            }
        } catch (RuntimeException failure) {
            header.setInventoryCloseState((fmConfirmed ? CloseState.REVIEW_REQUIRED : CloseState.ERROR).name());
            record(context, code, step, failure);
        }
        final boolean success = closed;
        boolean updated = inTransaction(false, () -> {
            if (writer.updateInventoryProgress(context, header, version, requestStatus) != 1) {
                return false;
            }
            if (success) {
                record(context, code, AUTO_STEP, null);
            }
            return true;
        });
        if (!updated) {
            record(context, code, step,
                    new BusinessException(ApplicationConstants.ValidationCode.gr_inventory_progress_conflict));
            if (fmConfirmed) {
                GrHeader current = loadHeader(context, code);
                Long currentVersion = current.getVersion();
                String currentRequest = current.getRequestStatus();
                current.setInventoryCloseState(CloseState.REVIEW_REQUIRED.name());
                inTransaction(false,
                        () -> writer.updateInventoryProgress(context, current, currentVersion, currentRequest));
            }
        }
        return localView(context, loadHeader(context, code));
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public GrHeader closeManually(RequestContext context, Long id) {
        GrHeader initial =
                inTransaction(true, () -> headers.findByCompanyIdAndId(context.getCompanyId(), id).map(this::detached)
                        .orElseThrow(() -> new BusinessException(ApplicationConstants.ValidationCode.request_invalid)));
        return locks.executeInventoryProgress(context.getCompanyId(), initial.getCode(), () -> {
            GrHeader header = loadHeader(context, initial.getCode());
            Long version = header.getVersion();
            String requestStatus = header.getRequestStatus();
            ValidateUtils.validateStatusClose(ApplicationConstants.BusinessType.GR.getValue(), requestStatus,
                    header.getStatus());
            try {
                fm.getObject()
                        .closeDataStrict(context, ApplicationConstants.BusinessType.GR.getValue(), header.getCode());
                header.updateRequestStatus(context);
                header.setInventoryCloseState(CloseState.CLOSED.name());
                header.setInventoryClosed(false);
                inTransaction(false, () -> {
                    if (writer.updateInventoryProgress(context, header, version, requestStatus) != 1) {
                        throw new BusinessException(ApplicationConstants.ValidationCode.gr_inventory_progress_conflict);
                    }
                    record(context, header.getCode(), MANUAL_STEP, null);
                    return true;
                });
                // Trả đúng version/audit đã commit sau native CAS, không trả snapshot trước cập nhật.
                return loadHeader(context, header.getCode());
            } catch (RuntimeException failure) {
                record(context, header.getCode(), MANUAL_STEP, failure);
                if (failure instanceof BusinessException businessFailure
                        && ApplicationConstants.ValidationCode.gr_inventory_progress_conflict.getCode()
                        .equals(businessFailure.getCode())) {
                    throw businessFailure;
                }
                throw new BusinessException(ApplicationConstants.ValidationCode.error_fm_service, failure.getMessage());
            }
        });
    }

    /**
     * Chạy sau commit GR: lỗi ngân sách PO nguồn không chặn phát sự kiện sang Kho.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void closeSourceOrders(RequestContext context, Long headerId) {
        List<GrTransaction> sources = loadSources(context, headerId);
        Set<String> sourceCodes = sources.stream().map(GrTransaction::getRefHeaderCode)
                .filter(code -> code != null && !code.isBlank()).collect(Collectors.toSet());
        if (sourceCodes.isEmpty()) {
            return;
        }
        String grCode = inTransaction(true, () -> headers.findByCompanyIdAndId(context.getCompanyId(), headerId)
                .orElseThrow(() -> new BusinessException(ApplicationConstants.ValidationCode.request_invalid))
                .getCode());
        Set<String> eligible = inTransaction(true, () -> StaticContextAccessor.getBean(GrHeaderService.class)
                .getCloseHeaderCodesByRefUsage(context, sourceCodes, ApplicationConstants.BusinessType.PO));
        Set<String> confirmed = new HashSet<>();
        // FM hiện chỉ có endpoint từng chứng từ. Không giữ transaction DB trong vòng gọi FM.
        for (String code : eligible) {
            try {
                fm.getObject().closeDataStrict(context, ApplicationConstants.BusinessType.PO.getValue(), code);
                confirmed.add(code);
            } catch (RuntimeException failure) {
                record(context, grCode, "PO_BUDGET_CLOSE", new BusinessException(
                        ApplicationConstants.ValidationCode.error_fm_service, code + ": " + failure.getMessage()));
            }
        }
        if (confirmed.isEmpty()) {
            return;
        }
        Set<String> stillEligible = inTransaction(true, () -> StaticContextAccessor.getBean(GrHeaderService.class)
                .getCloseHeaderCodesByRefUsage(context, confirmed, ApplicationConstants.BusinessType.PO));
        confirmed.retainAll(stillEligible);
        if (!confirmed.isEmpty()) {
            inTransaction(false, () -> orders.updateOrderStatusClose(
                    context.getCompanyId(), confirmed, Instant.now()));
        }
    }

    private GrHeader loadHeader(RequestContext context, String code) {
        return inTransaction(true, () -> {
            GrHeader managed = headers.findByCompanyIdAndCode(context.getCompanyId(), code).orElseThrow(() ->
                    new BusinessException(ApplicationConstants.ValidationCode.gr_header_not_found_ref_code_param,
                            code));
            // Không sửa entity managed/OIV ngoài transaction; chỉ native CAS được ghi kết quả cuối.
            return detached(managed);
        });
    }

    private GrHeader detached(GrHeader managed) {
        GrHeader snapshot = new GrHeader();
        BeanUtils.copyProperties(managed, snapshot);
        // OIV có thể giữ EntityManager qua nhiều transaction ngắn. Gỡ cache cấp một để lần đọc
        // sau native CAS hoặc sau khi chờ Redis không trả entity/version cũ.
        entityManager.detach(managed);
        return snapshot;
    }

    private List<GrTransaction> loadSources(RequestContext context, Long id) {
        return inTransaction(true, () -> {
            try (Stream<GrTransaction> rows = transactions.findByCompanyIdAndHeaderId(context.getCompanyId(), id)) {
                List<GrTransaction> result = rows.filter(
                        line -> !Integer.valueOf(ApplicationConstants.ENTITY_INACTIVE).equals(line.getStatus())
                                && !ApplicationConstants.STATUS_CANCELLED.equals(line.getStatus())
                                && line.getQuantity() != null && line.getQuantity().signum() > 0).toList();
                result.forEach(entityManager::detach);
                return result;
            }
        });
    }

    private Map<Long, ItemDTO> loadItems(RequestContext context, List<GrTransaction> sources,
                                         List<GrInventoryProgressDTO.Line> snapshot) {
        Map<Long, GrTransaction> byId =
                sources.stream().collect(Collectors.toMap(GrTransaction::getId, Function.identity()));
        Set<Long> ids = snapshot.stream().filter(line -> byId.containsKey(line.sourceTransId()))
                .filter(line -> !sameUnit(line.unit(), byId.get(line.sourceTransId()).getUnit()))
                .map(line -> byId.get(line.sourceTransId()).getItemId()).collect(Collectors.toSet());
        return ids.isEmpty() ? Map.of() : catalog.itemsWithExchangesByIds(context, ids);
    }

    private <T> T inTransaction(boolean readOnly, Supplier<T> action) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.setReadOnly(readOnly);
        return template.execute(status -> action.get());
    }

    private GrInventoryProgressDTO localView(RequestContext context, GrHeader header) {
        return inTransaction(true, () -> view(context, header));
    }

    static Progress calculate(List<GrTransaction> sources, List<GrInventoryProgressDTO.Line> snapshot,
                              Map<Long, ItemDTO> items) {
        if (sources.isEmpty()) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
        }
        Map<Long, GrTransaction> byId = sources.stream().collect(Collectors.toMap(
                GrTransaction::getId, Function.identity()));
        Map<Long, BigDecimal> approved = new HashMap<>();
        boolean pending = false;
        boolean draft = false;
        for (GrInventoryProgressDTO.Line line : snapshot) {
            GrTransaction source = byId.get(line.sourceTransId());
            if (source == null || line.quantity() == null || line.quantity().signum() < 0
                    || !List.of(ApplicationConstants.STATUS_APPROVED, ApplicationConstants.STATUS_PENDING,
                    ApplicationConstants.STATUS_NEW).contains(line.status())) {
                throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
            }
            if (line.quantity().signum() == 0) {
                continue;
            }
            if (ApplicationConstants.STATUS_APPROVED.equals(line.status())) {
                BigDecimal quantity = sameUnit(line.unit(), source.getUnit()) ? line.quantity()
                        : RefUsagePoService.convertToBaseQuantity(items.get(source.getItemId()),
                        line.unit(), line.quantity(), source.getUnit());
                approved.merge(source.getId(), quantity, BigDecimal::add);
            } else if (ApplicationConstants.STATUS_PENDING.equals(line.status())) {
                pending = true;
            } else {
                draft = true;
            }
        }
        boolean complete = true;
        boolean used = false;
        for (GrTransaction source : sources) {
            BigDecimal quantity = approved.getOrDefault(source.getId(), BigDecimal.ZERO);
            if (quantity.compareTo(source.getQuantity()) > 0) {
                throw new BusinessException(ApplicationConstants.ValidationCode.request_invalid);
            }
            complete &= quantity.compareTo(source.getQuantity()) == 0;
            used |= quantity.signum() > 0;
        }
        if (complete) {
            return Progress.COMPLETE;
        }
        if (used) {
            return Progress.PARTIAL;
        }
        if (pending) {
            return Progress.PENDING;
        }
        return draft ? Progress.DRAFT : Progress.NONE;
    }

    private static boolean sameUnit(String left, String right) {
        return left != null && right != null && !left.isBlank() && left.trim().equalsIgnoreCase(right.trim());
    }

    private GrInventoryProgressDTO view(RequestContext context, GrHeader header) {
        List<GrInventoryProgressDTO.Attempt> attempts = logRepo
                .findByCompanyIdAndCodeAndTypeOrderByStartDateDescIdDesc(context.getCompanyId(), header.getCode(),
                        ApplicationConstants.BusinessType.GR_PO.getValue(), PageRequest.of(0, 20))
                .map(entry -> new GrInventoryProgressDTO.Attempt(entry.getId(), entry.getStartDate(),
                        entry.getMethod(), entry.getState(), entry.getMessageError())).getContent();
        return new GrInventoryProgressDTO(header.getCode(), header.getInventoryProgress(),
                header.getInventoryCloseState(), header.getRequestStatus(), attempts, null);
    }

    private void record(RequestContext context, String code, String step, RuntimeException failure) {
        LogSyncData entry = LogSyncData.of(context, code, step, ApplicationConstants.BusinessType.GR_PO.getValue(),
                (failure == null ? ApplicationConstants.LogSyncDataStatus.SUCCESS
                        : ApplicationConstants.LogSyncDataStatus.ERROR).name());
        entry.setEndDate(Instant.now());
        entry.setMessageError(failure == null ? null : failure.getMessage());
        if (failure == null) {
            logRepo.save(entry);
        } else {
            logs.saveLog(entry);
        }
    }
}
