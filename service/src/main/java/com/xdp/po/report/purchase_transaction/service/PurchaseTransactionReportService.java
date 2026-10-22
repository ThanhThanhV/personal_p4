package com.xdp.po.report.purchase_transaction.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.dto.PageResponse;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.po.report.common.ReportFilters;
import com.xdp.po.report.common.ReportPaging;
import com.xdp.po.report.purchase_transaction.repository.PurchaseSourceReportRepository;
import com.xdp.po.report.purchase_transaction.repository.PurchaseSourceReportRepository.PurchaseSource;
import com.xdp.po.report.purchase_transaction.repository.PurchaseSourceReportRepository.SourceKey;
import com.xdp.po.report.purchase_transaction.client.PurchaseTransactionReportClient;
import com.xdp.po.report.purchase_transaction.dto.*;
import com.xdp.po.report.purchase_transaction.service.PurchaseMovementValuation.ValuedMovement;
import com.xdp.po.utils.ApplicationConstants.Report;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransactionType;
import com.xdp.scm_inv.sdk.utils.ApplicationConstants.TransferType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Lập báo cáo các giao dịch truy được về PO và gom chi tiết theo nhà cung cấp.
 *
 * <p>Đọc nguồn Kho theo batch, tính tiền tại PO, ghép GR–PO trong một query rồi mới
 * loại nguồn không có PO, lọc mã PO/nhà cung cấp, gom nhóm và phân trang.
 * Không giữ transaction DB trong lúc gọi HTTP.</p>
 */
@Service
@RequiredArgsConstructor
public class PurchaseTransactionReportService {

    private static final Comparator<ValuedMovement> ROW_ORDER = Comparator
            .comparing((ValuedMovement value) -> value.source().documentDate())
            .reversed()
            .thenComparing(
                    value -> value.source().documentCode(),
                    Comparator.nullsLast(Comparator.reverseOrder())
            )
            .thenComparing(value -> value.source().transactionId())
            .thenComparing(value -> value.source().movementId());

    private final PurchaseSourceReportRepository repository;
    private final PurchaseTransactionReportClient client;
    private final MessageSource messages;

    /**
     * Bộ chọn mã PO của UI: tìm chứa mã, phân trang DB, không lấy movement hoặc danh mục Kho/MD.
     * Không giới hạn ngày PO để UI chọn được PO cũ có điều chỉnh/điều chuyển phát sinh trong kỳ.
     */
    public PageResponse<String> poCodes(RequestContext context, String keyword, int page, int size) {
        validateLookup(context, page, size);

        return repository.findPoCodes(context.getCompanyId(), ReportFilters.keyword(keyword), page, size);
    }

    /**
     * Bộ chọn không bắt buộc kỳ; dùng validate chung thay vì lỗi thiếu ngày của báo cáo.
     */
    private void validateLookup(RequestContext context, int page, int size) {
        ReportPaging.validate(page, size, ValidationCode.request_invalid);
        if (context == null || context.getCompanyId() == null || context.getCompanyId() <= 0) {
            throw new BusinessException(ValidationCode.request_invalid);
        }
    }

    /**
     * Phân trang theo nhà cung cấp, giữ nguyên toàn bộ chi tiết của từng nhóm.
     */
    public PurchaseTransactionReportResponse search(
            RequestContext context,
            PurchaseTransactionReportRequest request,
            int page,
            int size
    ) {
        // 1. Kiểm tra paging trước I/O; base response cắt nhóm và tính tổng trên đủ dataset.
        ReportPaging.validate(page, size, ValidationCode.report_purchase_transaction_invalid_request);
        List<PurchaseTransactionReportGroup> groups = report(context, request);

        return new PurchaseTransactionReportResponse(groups, page, size);
    }

    /**
     * Dùng cùng quy tắc với search nhưng trả đủ nhóm để UI xuất/in báo cáo.
     */
    public List<PurchaseTransactionReportGroup> export(
            RequestContext context,
            PurchaseTransactionReportRequest request
    ) {
        return report(context, request);
    }

    private List<PurchaseTransactionReportGroup> report(
            RequestContext context,
            PurchaseTransactionReportRequest request
    ) {
        // 1. Kiểm tra tenant/kỳ và chuẩn hóa trên bản sao; request gốc được giữ để caller dùng lại.
        PurchaseTransactionReportRequest filter = normalize(context, request);

        // 2. Phân bổ trên đủ lô của dòng Kho trước khi loại lô không thuộc PO để không dồn thừa tiền.
        List<PurchaseTransactionMovement> raw = client.movements(context, filter);
        List<ValuedMovement> movements = PurchaseMovementValuation.value(raw);
        if (movements.isEmpty()) {
            return List.of();
        }

        // 3. Query GR–PO một batch; giữ PO hợp lệ, lọc ID hàng/mã PO/mã vendor rồi gom nhóm.
        Map<SourceKey, PurchaseSource> sources = loadPurchaseSources(context, movements);
        Map<String, List<ValuedMovement>> byVendor = groupByVendor(movements, sources, filter);
        if (byVendor.isEmpty()) {
            return List.of();
        }

        // 4. Nạp vendor/đơn vị theo batch trước vòng dựng UI; vòng xử lý không gọi API hoặc DB.
        Set<String> vendorCodes = byVendor.keySet().stream()
                .filter(code -> !code.isBlank())
                .collect(Collectors.toSet());
        Map<String, VendorDTO> vendors = client.vendors(context, vendorCodes);
        // PO lưu mã vendor, không lưu ID MD: chỉ lọc ID sau khi ghép danh mục theo batch.
        // Định giá đã hoàn tất trước bước này; paging/totals chỉ nhìn các nhóm còn thỏa bộ lọc.
        Set<Long> selectedVendorIds = new HashSet<>(filter.getVendorIds());
        if (!selectedVendorIds.isEmpty()) {
            byVendor.entrySet().removeIf(entry -> {
                VendorDTO vendor = vendors.get(entry.getKey());
                return vendor == null || !selectedVendorIds.contains(vendor.getId());
            });
        }
        if (byVendor.isEmpty()) {
            return List.of();
        }

        Map<String, String> units = client.unitNames(context);

        // 5. Dựng groups/rows bằng các DTO kế thừa base; search phân trang, export giữ toàn bộ.
        return createGroups(byVendor, sources, vendors, units);
    }

    /**
     * Một query riêng báo cáo lấy toàn bộ cặp GR nguồn; không tìm GR hoặc PO theo từng movement.
     */
    private Map<SourceKey, PurchaseSource> loadPurchaseSources(
            RequestContext context,
            List<ValuedMovement> movements
    ) {
        Set<Long> sourceIds = movements.stream()
                .map(value -> value.source().sourceGrTransactionId())
                .collect(Collectors.toSet());
        Set<String> sourceCodes = movements.stream()
                .map(value -> value.source().sourceGrCode())
                .collect(Collectors.toSet());

        return repository.findSources(context.getCompanyId(), sourceIds, sourceCodes).stream()
                .collect(Collectors.toMap(PurchaseSource::key, source -> source));
    }

    /**
     * Chỉ giữ movement có GR nguồn ghép đúng về PO, lọc ID hàng/mã PO/mã vendor rồi gom nhóm.
     * Có supplier không thay thế được quan hệ PO; thiếu supplier không làm mất dòng đã có PO.
     */
    private Map<String, List<ValuedMovement>> groupByVendor(
            List<ValuedMovement> movements,
            Map<SourceKey, PurchaseSource> sources,
            PurchaseTransactionReportRequest filter
    ) {
        Set<String> poCodes = new HashSet<>(filter.getPoCodes());
        Set<String> vendorCodes = new HashSet<>(filter.getVendorCodes());
        Set<Long> itemIds = new HashSet<>(filter.getItemIds());
        Map<String, List<ValuedMovement>> byVendor = new TreeMap<>();

        for (ValuedMovement valued : movements) {
            PurchaseTransactionMovement movement = valued.source();
            SourceKey key = new SourceKey(movement.sourceGrCode(), movement.sourceGrTransactionId());
            PurchaseSource source = sources.get(key);

            if (source == null) {
                throw new BusinessException(ValidationCode.report_purchase_transaction_invalid_source);
            }

            // GR mua trực tiếp không có PO và mọi phát sinh theo lô của GR đó đều ngoài báo cáo.
            // Kiểm tra sau định giá để phần tiền của lô không PO không bị dồn sang lô thuộc PO.
            if (source.poCode() == null || source.poCode().isBlank()) {
                continue;
            }

            if (!poCodes.isEmpty() && !poCodes.contains(source.poCode())) {
                continue;
            }

            // ID hàng lấy trực tiếp từ dòng GR đã xác thực trong DB PO, không suy ngược từ mã Kho.
            if (!itemIds.isEmpty() && !itemIds.contains(source.itemId())) {
                continue;
            }

            // Đã xác định được PO nhưng thiếu supplier: giữ nhóm "Chưa xác định nhà cung cấp".
            String vendorCode = source.vendorCode() == null || source.vendorCode().isBlank()
                    ? ""
                    : source.vendorCode();
            if (!vendorCodes.isEmpty() && !vendorCodes.contains(vendorCode)) {
                continue;
            }

            byVendor.computeIfAbsent(vendorCode, ignored -> new ArrayList<>()).add(valued);
        }

        return byVendor;
    }

    /**
     * Chỉ dựng response từ dữ liệu đã nạp; không query hoặc gọi API trong vòng lặp.
     */
    private List<PurchaseTransactionReportGroup> createGroups(
            Map<String, List<ValuedMovement>> byVendor,
            Map<SourceKey, PurchaseSource> sources,
            Map<String, VendorDTO> vendors,
            Map<String, String> units
    ) {
        List<PurchaseTransactionReportGroup> groups = new ArrayList<>();

        byVendor.forEach((vendorCode, entries) -> {
            entries.sort(ROW_ORDER);
            List<PurchaseTransactionReportRow> rows = new ArrayList<>();

            for (ValuedMovement valued : entries) {
                PurchaseTransactionMovement movement = valued.source();
                SourceKey key = new SourceKey(movement.sourceGrCode(), movement.sourceGrTransactionId());
                rows.add(createRow(rows.size() + 1L, valued, sources.get(key), units));
            }

            groups.add(PurchaseTransactionReportGroup.builder()
                    .vendorCode(vendorCode.isEmpty() ? null : vendorCode)
                    .vendorName(vendorName(vendorCode, vendors.get(vendorCode)))
                    .rows(List.copyOf(rows))
                    .build());
        });

        return List.copyOf(groups);
    }

    private PurchaseTransactionReportRow createRow(
            long rowNumber,
            ValuedMovement valued,
            PurchaseSource source,
            Map<String, String> units
    ) {
        PurchaseTransactionMovement movement = valued.source();
        String transactionName = messages.getMessage(
                transactionMessage(movement),
                null,
                LocaleContextHolder.getLocale()
        );

        // Builder kế thừa các cột base; chỉ bổ sung dữ liệu đặc thù PO/lô/movement tại đây.
        return PurchaseTransactionReportRow.builder()
                .rowNumber(rowNumber)
                .documentDate(movement.documentDate())
                .documentCode(movement.documentCode())
                .referenceDocument(movement.referenceDocument())
                .poCode(source.poCode())
                .itemCode(movement.itemCode())
                .itemName(movement.itemName())
                .lotCode(movement.lotCode())
                .serialNumbers(movement.serialNumbers())
                .unit(movement.unit())
                .unitName(units.getOrDefault(movement.unit(), movement.unit()))
                .transaction(movement.transaction())
                .transactionType(transactionName)
                .quantity(valued.quantity())
                .unitPrice(valued.unitPrice())
                .amount(valued.amount())
                .currency(movement.currency())
                .glDocumentCode(movement.glDocumentCode())
                .movementDirection(movement.movementDirection())
                .warehouseCode(movement.warehouseCode())
                .warehouseName(movement.warehouseName())
                .relatedWarehouseCode(movement.relatedWarehouseCode())
                .relatedWarehouseName(movement.relatedWarehouseName())
                .build();
    }

    /**
     * Ưu tiên tên Anh theo locale; tên danh mục thiếu thì dùng tên Việt hoặc mã vendor.
     */
    private String vendorName(String code, VendorDTO vendor) {
        if (code.isEmpty()) {
            return messages.getMessage(
                    "report.purchase_transaction.vendor.unspecified",
                    null,
                    LocaleContextHolder.getLocale()
            );
        }

        if (vendor == null) {
            return code;
        }

        String preferred = "en".equals(LocaleContextHolder.getLocale().getLanguage())
                ? vendor.getNameEnPri()
                : vendor.getNameViPri();
        if (preferred != null && !preferred.isBlank()) {
            return preferred;
        }

        return vendor.getNameViPri() == null || vendor.getNameViPri().isBlank()
                ? code
                : vendor.getNameViPri();
    }

    /**
     * Điều chuyển dùng nhãn xuất/nhập theo vế; các nghiệp vụ còn lại dùng mã TransactionType.
     */
    private String transactionMessage(PurchaseTransactionMovement movement) {
        if (TransactionType.TRANSFER.getValue().equals(movement.transaction())) {
            return TransferType.SOURCE.name().equals(movement.movementDirection())
                    ? Report.TRANSFER_OUT_MESSAGE
                    : Report.TRANSFER_IN_MESSAGE;
        }

        return Report.PURCHASE_TRANSACTION_MESSAGES.get(movement.transaction());
    }

    /**
     * Chuẩn hóa trên bản sao để search/export không làm thay đổi payload caller đang tái sử dụng.
     */
    private PurchaseTransactionReportRequest normalize(
            RequestContext context,
            PurchaseTransactionReportRequest request
    ) {
        ReportFilters.validatePeriod(context, request, ValidationCode.report_purchase_transaction_invalid_request);

        List<String> transactions = ReportFilters.uppercaseCodes(request.getTransactions());
        List<String> supported = Report.PURCHASE_TRANSACTION_TYPES;
        if (!supported.containsAll(transactions)) {
            throw new BusinessException(ValidationCode.report_purchase_transaction_invalid_request);
        }

        PurchaseTransactionReportRequest result = new PurchaseTransactionReportRequest();
        ReportFilters.copyItemFilters(request, result);
        result.setTransactions(transactions.isEmpty() ? supported : transactions);
        result.setPoCodes(ReportFilters.codes(request.getPoCodes()));
        result.setVendorCodes(ReportFilters.codes(request.getVendorCodes()));
        result.setVendorIds(ReportFilters.ids(request.getVendorIds()));

        return result;
    }
}
