package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.po.dto.ExecutePurchaseReportRowDTO;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;
import com.xdp.po.dto.response.ExecutePurchaseReportResponse;
import com.xdp.po.dto.search.ReportSearch;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.po.service.support.EntityReferenceResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ExecutePurchaseReportService {

    final PoTransactionRepo poTransactionRepo;

    final ExecuteCrmMdService executeCrmMdService;

    final PoHeaderRepo poHeaderRepository;

    final GrTransactionRepo grTransactionRepository;

    final PurchaseRequisitionReportService purchaseRequisitionReportService;

    final EntityReferenceResolver entityReferenceResolver;

    private static final Set<String> DEFAULT_STRING_SET = Set.of("#");

    private static final Set<Integer> DEFAULT_INT_SET = Set.of(-1);

    private static final ZoneId ZONE_VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private static <T> Set<T> orDefault(Set<T> values, Set<T> defaultValues) {
        return (values == null || values.isEmpty()) ? defaultValues : values;
    }

    // Không truyền fromDate/toDate thì mặc định lấy từ đầu đến cuối năm hiện tại
    private static Instant orDefaultFromDate(Instant fromDate) {
        return Objects.requireNonNullElseGet(fromDate, () -> {
            int year = LocalDate.now(ZONE_VN).getYear();
            return LocalDate.of(year, 1, 1)
                    .atStartOfDay(ZONE_VN)
                    .toInstant();
        });
    }

    private static Instant orDefaultToDate(Instant toDate) {
        return Objects.requireNonNullElseGet(toDate, () -> {
            int year = LocalDate.now(ZONE_VN).getYear();
            return LocalDate.of(year, 12, 31)
                    .atTime(23, 59, 59)
                    .atZone(ZONE_VN)
                    .toInstant();
        });
    }

    public List<ExecutePurchaseReportResponse> getReport(RequestContext context, ReportSearch request) {
        Long companyId = context.getCompanyId();

        Set<Long> warehouseIds = ObjectUtils.isEmpty(request.getWarehouseIds())
                ? Set.of(-1L)
                : new HashSet<>(request.getWarehouseIds());

        Set<Long> itemIds = ObjectUtils.isEmpty(request.getItemIds())
                ? Set.of(-1L)
                : new HashSet<>(request.getItemIds());

        List<PoHeader> headers = poHeaderRepository.searchForPurchaseReport(
                companyId,
                request.getKeyword(),
                orDefaultFromDate(request.getFromDate()),
                orDefaultToDate(request.getToDate()),
                orDefault(request.getStatuses(), DEFAULT_INT_SET),
                orDefault(request.getTypes(), DEFAULT_STRING_SET),
                orDefault(request.getVendorCodes(), DEFAULT_STRING_SET),
                orDefault(request.getCurrencyCodes(), DEFAULT_STRING_SET),
                warehouseIds,
                itemIds
        );
        if (headers.isEmpty()) return Collections.emptyList();

        Set<String> poCodes = headers.stream()
                .map(PoHeader::getCode).collect(Collectors.toSet());
        Set<String> supplierCodes = headers.stream()
                .map(PoHeader::getSupplier).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> typeCodes = headers.stream()
                .map(PoHeader::getType).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, List<PoTransaction>> poTransByHeaderCode = fetchPoTransactions(companyId, poCodes);
        List<PoTransaction> allTransactions = poTransByHeaderCode.values().stream().flatMap(List::stream).toList();
        Map<Long, ItemDTO> itemsById = entityReferenceResolver.getItemsMapByIds(context,
                allTransactions.stream().map(PoTransaction::getItemId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, WarehouseDTO> warehousesById = entityReferenceResolver.getWarehousesMapByIds(context,
                allTransactions.stream().map(PoTransaction::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet()));

        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);

        Map<String, PurTypeDTO> purTypeMap = purchaseRequisitionReportService.fetchPurTypes(companyId, typeCodes);

        Set<String> warehouseCodes = poTransByHeaderCode.values().stream()
                .flatMap(List::stream)
                .map(PoTransaction::getWarehouseId).map(warehousesById::get).filter(Objects::nonNull).map(WarehouseDTO::getCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, WarehouseDTO> warehouseMap = purchaseRequisitionReportService.fetchWarehouses(context, warehouseCodes);
        Map<String, String> unitNameMap = purchaseRequisitionReportService.fetchUnits(companyId); // Mã -> tên

        List<GrTransaction> grList = grTransactionRepository.findByCompanyIdAndRefHeaderCodeIn(companyId, poCodes);
        Map<String, Map<String, List<GrTransaction>>> grMap = new HashMap<>();
        for (GrTransaction gr : grList) {
            grMap.computeIfAbsent(gr.getRefHeaderCode(), k -> new HashMap<>())
                    .computeIfAbsent(gr.getRefCode(), k -> new ArrayList<>())
                    .add(gr);
        }

        List<ExecutePurchaseReportResponse> result = new ArrayList<>();

        for (PoHeader header : headers) {
            String poCode = header.getCode();
            List<PoTransaction> transactions = poTransByHeaderCode.get(poCode);
            if (transactions == null || transactions.isEmpty()) continue;

            String tenNhaCungCap = Optional.ofNullable(vendorMap.get(header.getSupplier()))
                    .map(VendorDTO::getNameViPri).orElse(null);
            String tenLoaiDon = Optional.ofNullable(purTypeMap.get(header.getType()))
                    .map(PurTypeDTO::getName).orElse(null);
            String tenCurrency = unitNameMap.get(header.getCurrency()); // Giống join sai của query: lấy tên unit từ currency
            String trangThai = purchaseRequisitionReportService.mapStatus(header.getStatus());
            BigDecimal tyGia = header.getExchangeRate() != null ? header.getExchangeRate() : BigDecimal.ZERO;

            for (PoTransaction trans : transactions) {
                if (!itemIds.contains(-1L) && (trans.getItemId() == null || !itemIds.contains(trans.getItemId()))) {
                    continue;
                }
                String transCode = trans.getCode();
                BigDecimal soLuongYc = trans.getQuantity();
                String tenKho = Optional.ofNullable(warehousesById.get(trans.getWarehouseId()))
                        .map(WarehouseDTO::getName).orElse(null);
                String tenDonViTinh = unitNameMap.get(trans.getUnit());

                // Lấy danh sách GR của dòng này
                List<GrTransaction> grs = grMap.getOrDefault(poCode, Collections.emptyMap())
                        .getOrDefault(transCode, Collections.emptyList());

                if (grs.isEmpty()) {
                    // Không có GR: tạo một dòng với số lượng nhập = 0
                    result.add(new ExecutePurchaseReportResponse(
                            header.getOrderDate(),
                            poCode,
                            tenLoaiDon,
                            tenNhaCungCap,
                            tenCurrency,
                            tyGia,
                            Optional.ofNullable(itemsById.get(trans.getItemId())).map(ItemDTO::getCode).orElse(null),
                            trans.getItemName(),
                            tenKho,
                            tenDonViTinh,
                            soLuongYc,
                            BigDecimal.ZERO,
                            soLuongYc,           // còn lại = yêu cầu
                            null,
                            trangThai
                    ));
                } else {
                    // Có GR: tạo một dòng cho mỗi GR
                    for (GrTransaction gr : grs) {
                        BigDecimal daNhap = gr.getQuantity();
                        BigDecimal conLai = soLuongYc.subtract(daNhap);
                        result.add(new ExecutePurchaseReportResponse(
                                header.getOrderDate(),
                                poCode,
                                tenLoaiDon,
                                tenNhaCungCap,
                                tenCurrency,
                                tyGia,
                                Optional.ofNullable(itemsById.get(trans.getItemId())).map(ItemDTO::getCode).orElse(null),
                                trans.getItemName(),
                                tenKho,
                                tenDonViTinh,
                                soLuongYc,
                                daNhap,
                                conLai,
                                gr.getHeaderCode(),
                                trangThai
                        ));
                    }
                }
            }
        }

        return result;
    }


    public Page<ExecutePurchaseReportResponse> getReport(RequestContext context, ReportSearch request, Pageable pageable) {
        Long companyId = context.getCompanyId();

        Set<Long> warehouseIds = ObjectUtils.isEmpty(request.getWarehouseIds())
                ? Set.of(-1L)
                : new HashSet<>(request.getWarehouseIds());

        Set<Long> itemIds = ObjectUtils.isEmpty(request.getItemIds())
                ? Set.of(-1L)
                : new HashSet<>(request.getItemIds());

        Page<ExecutePurchaseReportRowDTO> rows = poTransactionRepo.searchPurchaseReportRows(
                companyId,
                request.getKeyword(),
                orDefaultFromDate(request.getFromDate()),
                orDefaultToDate(request.getToDate()),
                orDefault(request.getStatuses(), DEFAULT_INT_SET),
                orDefault(request.getTypes(), DEFAULT_STRING_SET),
                orDefault(request.getVendorCodes(), DEFAULT_STRING_SET),
                orDefault(request.getCurrencyCodes(), DEFAULT_STRING_SET),
                warehouseIds,
                itemIds,
                pageable
        );
        if (rows.isEmpty()) return Page.empty(pageable);

        List<ExecutePurchaseReportRowDTO> content = rows.getContent();
        entityReferenceResolver.resolveExecutePurchaseReportRows(context, content);

        Set<String> supplierCodes = content.stream()
                .map(ExecutePurchaseReportRowDTO::getSupplierCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> typeCodes = content.stream()
                .map(ExecutePurchaseReportRowDTO::getTypeCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> warehouseCodes = content.stream()
                .map(ExecutePurchaseReportRowDTO::getWarehouseCode).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);
        Map<String, PurTypeDTO> purTypeMap = purchaseRequisitionReportService.fetchPurTypes(companyId, typeCodes);
        Map<String, WarehouseDTO> warehouseMap = purchaseRequisitionReportService.fetchWarehouses(context, warehouseCodes);
        Map<String, String> unitNameMap = purchaseRequisitionReportService.fetchUnits(companyId); // Mã -> tên

        return rows.map(row -> {
            BigDecimal soLuongYc = row.getQuantity();
            BigDecimal daNhap = row.getGrQuantity() != null ? row.getGrQuantity() : BigDecimal.ZERO;
            BigDecimal conLai = soLuongYc.subtract(daNhap);

            return ExecutePurchaseReportResponse.builder()
                    .orderDate(row.getOrderDate())
                    .purchaseCode(row.getPoCode())
                    .purchaseOrderType(Optional.ofNullable(purTypeMap.get(row.getTypeCode()))
                            .map(PurTypeDTO::getName).orElse(null))
                    .supplierName(Optional.ofNullable(vendorMap.get(row.getSupplierCode()))
                            .map(VendorDTO::getNameViPri).orElse(null))
                    .currency(unitNameMap.get(row.getCurrency())) // Giống join sai của query cũ: lấy tên unit từ currency
                    .exchangeRate(row.getExchangeRate() != null ? row.getExchangeRate() : BigDecimal.ZERO)
                    .itemCode(row.getItemCode())
                    .itemName(row.getItemName())
                    .warehouseName(Optional.ofNullable(warehouseMap.get(row.getWarehouseCode()))
                            .map(WarehouseDTO::getName).orElse(null))
                    .unitOfMeasure(unitNameMap.get(row.getUnit()))
                    .requestedQuantity(soLuongYc)
                    .receivedQuantity(daNhap)
                    .remainingQuantity(conLai)
                    .referenceGrCode(row.getGrHeaderCode())
                    .status(purchaseRequisitionReportService.mapStatus(row.getStatus()))
                    .build();
        });
    }

    public Map<String, List<PoTransaction>> fetchPoTransactions(Long companyId, Set<String> headerCodes) {
        if (headerCodes.isEmpty()) return Collections.emptyMap();
        try {
            List<PoTransaction> list = poTransactionRepo.findByHeaderCodeInAndCompanyId(headerCodes, companyId);
            return list.stream().collect(Collectors.groupingBy(PoTransaction::getHeaderCode));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin PO tham chiếu", e);
            return Collections.emptyMap();
        }
    }
}
