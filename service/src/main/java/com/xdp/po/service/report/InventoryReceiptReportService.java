package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.scm.ItemDTO;
import com.xdp.po.dto.md.TransactionTypeDTO;
import com.xdp.po.dto.response.report.InventoryReceiptReportResponse;
import com.xdp.po.dto.search.report.ReportSearch;
import com.xdp.po.integration.MasterDataService;
import com.xdp.po.model.GrHeader;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.GrHeaderRepo;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import com.xdp.scm_inv.sdk.utils.UnitConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryReceiptReportService {

    final GrHeaderRepo grHeaderRepository;
    final GrTransactionRepo grTransactionRepository;
    final PoTransactionRepo poTransactionRepository;
    final PoHeaderRepo poHeaderRepository;
    final ExecuteCrmMdService executeCrmMdService;
    final MasterDataService masterDataService;
    final PurchaseRequisitionReportService purchaseRequisitionReportService;
    final com.xdp.scm_inv.sdk.client.ItemClient itemClient;

    public List<InventoryReceiptReportResponse> report(RequestContext context, ReportSearch request) {
        Long companyId = context.getCompanyId();

        // 1. Lấy tất cả phiếu nhập (GR) của công ty, có thể lọc theo ngày
        List<GrHeader> grHeaders = grHeaderRepository.findByCompanyIdAndTransaction(companyId, "GR");
        if (request.getFromDate() != null || request.getToDate() != null) {
            grHeaders = grHeaders.stream()
                    .filter(h ->
                            request.getFromDate() == null
                                    || !h.getTransDate().isBefore(request.getFromDate())
                    )
                    .filter(h ->
                            request.getToDate() == null
                                    || !h.getTransDate().isAfter(request.getToDate())
                    )
                    .toList();
        }
        if (grHeaders.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> grCodes = grHeaders.stream().map(GrHeader::getCode).collect(Collectors.toList());
        Set<Long> grHeaderIds = grHeaders.stream().map(GrHeader::getId).collect(Collectors.toSet());

        // 2. Lấy phiếu trả (GI) có ref_code thuộc danh sách mã phiếu nhập
        List<GrHeader> giHeaders = grHeaderRepository.findByCompanyIdAndTransactionAndRefCodeIn(companyId, "GI", grCodes);
        Set<Long> giHeaderIds = giHeaders.stream().map(GrHeader::getId).collect(Collectors.toSet());

        // 3. Lấy chi tiết giao dịch
        List<GrTransaction> grTransactions = grTransactionRepository.findByHeaderIdIn(grHeaderIds);
        List<GrTransaction> giTransactions = giHeaderIds.isEmpty()
                ? Collections.emptyList()
                : grTransactionRepository.findByHeaderIdIn(giHeaderIds);

        // 4. Gom nhóm dữ liệu trả: map (refGrCode -> (itemId -> list GrTransaction))
        Map<String, Map<String, List<GrTransaction>>> traMap = new HashMap<>();
        Map<String, Map<String, List<String>>> donTraMap = new HashMap<>(); // lưu mã phiếu trả cho từng item

        for (GrHeader giHeader : giHeaders) {
            String refGrCode = giHeader.getRefCode();
            List<GrTransaction> trans = giTransactions.stream()
                    .filter(t -> t.getHeaderId().equals(giHeader.getId()))
                    .toList();
            for (GrTransaction gt : trans) {
                String itemCode = gt.getItemCode();
                traMap.computeIfAbsent(refGrCode, k -> new HashMap<>())
                        .computeIfAbsent(itemCode, k -> new ArrayList<>())
                        .add(gt);
                donTraMap.computeIfAbsent(refGrCode, k -> new HashMap<>())
                        .computeIfAbsent(itemCode, k -> new ArrayList<>())
                        .add(giHeader.getCode());
            }
        }

        // 5. Lấy thông tin danh mục
        // 5a. Item
        Set<String> itemCodes = new HashSet<>();
        grTransactions.forEach(t -> itemCodes.add(t.getItemCode()));
        giTransactions.forEach(t -> itemCodes.add(t.getItemCode()));
        Map<String, ItemDTO> itemMap = purchaseRequisitionReportService.fetchItems(companyId, itemCodes);
        Map<String, com.xdp.scm_inv.sdk.dto.ItemDTO> scmItemMap = Collections.emptyMap();
        if (!itemCodes.isEmpty()) {
            try {
                scmItemMap = itemClient.getMapByCodes(context, itemCodes);
            } catch (Exception e) {
                log.error("Không thể lấy thông tin Item từ scm-inv SDK", e);
            }
        }

        // 5b. Warehouse
        Set<String> warehouseCodes = new HashSet<>();
        grTransactions.forEach(t -> warehouseCodes.add(t.getWarehouseCode()));
        giTransactions.forEach(t -> warehouseCodes.add(t.getWarehouseCode()));
        Map<String, WarehouseDTO> warehouseMap = purchaseRequisitionReportService.fetchWarehouses(context, warehouseCodes);

        // 5c. Unit (dùng cho cả đơn vị tính và loại tiền)
        Map<String, String> unitNameMap = purchaseRequisitionReportService.fetchUnits(companyId);

        // 5d. PO transaction: dùng groupingBy để giữ tất cả bản ghi kể cả duplicate code
        //     (tương đương INNER JOIN trong SQL — mỗi po_transaction match tạo ra 1 dòng kết quả)
        Set<String> poTransCodes = grTransactions.stream()
                .map(GrTransaction::getRefCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, List<PoTransaction>> poTransMultiMap = new HashMap<>();
        if (!poTransCodes.isEmpty()) {
            try {
                List<PoTransaction> poTransactions = poTransactionRepository.findByCompanyIdAndCodeIn(companyId, poTransCodes);
                poTransMultiMap = poTransactions.stream()
                        .collect(Collectors.groupingBy(PoTransaction::getCode));
            } catch (Exception e) {
                log.error("Không thể lấy thông tin PO transaction", e);
            }
        }

        // 5e. PoHeader: lấy tất cả headerId từ tất cả po_transactions (bao gồm duplicate)
        Set<Long> poHeaderIds = poTransMultiMap.values().stream()
                .flatMap(List::stream)
                .map(PoTransaction::getHeaderId)
                .collect(Collectors.toSet());
        Map<Long, PoHeader> poHeaderMap = fetchPoHeaders(poHeaderIds);

        // 5f. Vendor
        Set<String> supplierCodes = poHeaderMap.values().stream()
                .map(PoHeader::getSupplier)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);

        // 5g. Transaction type
        Map<String, TransactionTypeDTO> transTypeMap = masterDataService.fetchTransactionTypeList(context);
        if (transTypeMap == null) transTypeMap = Collections.emptyMap();

        // 6. Duyệt từng dòng nhập để tạo DTO
        List<InventoryReceiptReportResponse> result = new ArrayList<>();

        for (GrHeader grHeader : grHeaders) {
            String trangThaiText = purchaseRequisitionReportService.mapStatus(grHeader.getStatus());
            String loaiGiaoDich = Optional.ofNullable(transTypeMap.get(grHeader.getTransCode()))
                    .map(TransactionTypeDTO::getName)
                    .orElse(null);
            String currencyName = unitNameMap.get(grHeader.getCurrency()); // lấy tên loại tiền

            List<GrTransaction> currentGrTrans = grTransactions.stream()
                    .filter(t -> t.getHeaderId().equals(grHeader.getId()))
                    .toList();

            for (GrTransaction grt : currentGrTrans) {
                com.xdp.scm_inv.sdk.dto.ItemDTO scmItem = scmItemMap.get(grt.getItemCode());

                // Lấy danh sách po_transactions match với ref_code của dòng này
                // Giống INNER JOIN trong SQL: nếu không có match thì bỏ dòng này
                List<PoTransaction> poTransList = poTransMultiMap.getOrDefault(grt.getRefCode(), Collections.emptyList());
                if (poTransList.isEmpty()) {
                    // Không có PO match → bỏ qua (tương đương INNER JOIN trong SQL nhap_kho CTE)
                    continue;
                }

                // Lấy danh sách phiếu trả cho item này trong phiếu nhập này
                List<GrTransaction> traList = traMap
                        .getOrDefault(grHeader.getCode(), Collections.emptyMap())
                        .getOrDefault(grt.getItemCode(), Collections.emptyList());
                List<String> donTraList = donTraMap
                        .getOrDefault(grHeader.getCode(), Collections.emptyMap())
                        .getOrDefault(grt.getItemCode(), Collections.emptyList());

                // Mỗi po_transaction match → tạo 1 nhóm dòng (giống INNER JOIN nhân bản row)
                for (PoTransaction poTrans : poTransList) {
                    PoHeader poHeader = poHeaderMap.get(poTrans.getHeaderId());
                    if (poHeader == null) {
                        // po_header không tồn tại → bỏ qua (tương đương INNER JOIN po_header trong SQL)
                        continue;
                    }

                    String vendorCode = poHeader.getSupplier();
                    String vendorName = Optional.ofNullable(vendorMap.get(vendorCode))
                            .map(VendorDTO::getNameViPri)
                            .orElse(null);
                    String poCode = poHeader.getCode();

                    if (traList.isEmpty()) {
                        // Không có phiếu trả → 1 dòng
                        InventoryReceiptReportResponse dto = buildDto(
                                grHeader, grt,
                                null, null, null, null,
                                vendorName, currencyName, trangThaiText, loaiGiaoDich, poCode,
                                itemMap, scmItem, warehouseMap, unitNameMap);
                        result.add(dto);
                    } else {
                        // Có phiếu trả → mỗi phiếu trả tạo 1 dòng (giống LEFT JOIN tra_ncc trong SQL)
                        for (int i = 0; i < traList.size(); i++) {
                            GrTransaction tra = traList.get(i);
                            String maDonTra = (i < donTraList.size()) ? donTraList.get(i) : null;
                            InventoryReceiptReportResponse dto = buildDto(
                                    grHeader, grt,
                                    tra.getUnitCost(),
                                    tra.getQuantity() != null ? BigDecimal.valueOf(tra.getQuantity()) : null,
                                    tra.getTotalAmount(),
                                    maDonTra,
                                    vendorName, currencyName, trangThaiText, loaiGiaoDich, poCode,
                                    itemMap, scmItem, warehouseMap, unitNameMap);
                            result.add(dto);
                        }
                    }
                }
            }
        }

        result.sort(Comparator.comparing(InventoryReceiptReportResponse::getTransactionDate)
                .thenComparing(InventoryReceiptReportResponse::getReceiptCode));
        return result;
    }

    private InventoryReceiptReportResponse buildDto(GrHeader grHeader,
                                                    GrTransaction grt,
                                                    BigDecimal donGiaTra,
                                                    BigDecimal soLuongTra,
                                                    BigDecimal tongTienTra,
                                                    String donTraNCC,
                                                    String vendorName,
                                                    String currencyName,
                                                    String trangThaiText,
                                                    String loaiGiaoDich,
                                                    String poCode,
                                                    Map<Long, ItemDTO> itemMap,
                                                    com.xdp.scm_inv.sdk.dto.ItemDTO scmItem,
                                                    Map<Long, WarehouseDTO> warehouseMap,
                                                    Map<String, String> unitNameMap) {
        InventoryReceiptReportResponse dto = new InventoryReceiptReportResponse();

        dto.setTransactionDate(grHeader.getTransDate());
        dto.setReceiptCode(grHeader.getCode());
        dto.setSupplierName(vendorName);
        dto.setCurrency(currencyName);
        dto.setExchangeRate(BigDecimal.valueOf(grHeader.getExchangeRate() != null ? grHeader.getExchangeRate() : 0D));

        dto.setItemCode(grt.getItemCode());
        ItemDTO item = itemMap.get(grt.getItemCode());
        dto.setItemName(item != null ? item.getName() : grt.getItemName());
        WarehouseDTO warehouse = warehouseMap.get(grt.getWarehouseCode());
        dto.setWarehouseName(warehouse != null ? warehouse.getName() : null);
        dto.setUnitOfMeasure(unitNameMap.get(grt.getUnit()));

        BigDecimal dgNhap = grt.getUnitCost() != null ? grt.getUnitCost() : BigDecimal.ZERO;
        BigDecimal slNhap = grt.getQuantity() != null ? BigDecimal.valueOf(grt.getQuantity()) : BigDecimal.ZERO;
        BigDecimal ttNhap = grt.getTotalAmount() != null ? grt.getTotalAmount() : BigDecimal.ZERO;
        dto.setPurchaseUnitPrice(dgNhap);
        dto.setPurchaseQuantity(slNhap);
        dto.setPurchaseTotalAmount(ttNhap);

        BigDecimal convertedPurchaseQuantity = BigDecimal.ZERO;
        BigDecimal convertedPurchaseUnitPrice = BigDecimal.ZERO;
        String standardUnitOfMeasure = null;

        if (scmItem != null) {
            String baseUnitCode = scmItem.getUnit();
            if (baseUnitCode != null) {
                standardUnitOfMeasure = unitNameMap.getOrDefault(baseUnitCode, baseUnitCode);
                Double grtQty = grt.getQuantity();
                if (grtQty != null) {
                    try {
                        Map<String, Double> exchange = UnitConverter.convertAll(scmItem, grt.getUnit(), grtQty);
                        Double baseQty = exchange.get(baseUnitCode);
                        if (baseQty != null) {
                            convertedPurchaseQuantity = BigDecimal.valueOf(baseQty);
                        }
                    } catch (Exception e) {
                        log.error("Lỗi khi quy đổi số lượng nhập kho cho item {}", grt.getItemCode(), e);
                    }
                }
            }
        }

        dto.setStandardUnitOfMeasure(standardUnitOfMeasure);
        dto.setConvertedPurchaseQuantity(convertedPurchaseQuantity);

        if (convertedPurchaseQuantity.compareTo(BigDecimal.ZERO) > 0) {
            convertedPurchaseUnitPrice = ttNhap.divide(convertedPurchaseQuantity, 4, java.math.RoundingMode.HALF_UP);
        }
        dto.setConvertedPurchaseUnitPrice(convertedPurchaseUnitPrice);

        dto.setDocumentDate(grHeader.getDocumentDate());

        // Thông tin trả
        dto.setReturnUnitPrice(donGiaTra != null ? donGiaTra : BigDecimal.ZERO);
        dto.setReturnQuantity(soLuongTra != null ? soLuongTra : BigDecimal.ZERO);
        dto.setReturnTotalAmount(tongTienTra != null ? tongTienTra : BigDecimal.ZERO);
        dto.setReturnOrderCode(donTraNCC);

        // Tính chênh lệch (dùng số lượng và tổng tiền trả đã được xử lý null)
        BigDecimal slTra = dto.getReturnQuantity(); // đã được set ở trên, không null
        BigDecimal ttTra = dto.getReturnTotalAmount();
        dto.setQuantityDifference(slNhap.subtract(slTra));
        dto.setAmountDifference(ttNhap.subtract(ttTra));

        dto.setStatus(trangThaiText);
        dto.setTransactionType(loaiGiaoDich);
        dto.setReferencePoCode(poCode);

        return dto;
    }

    private Map<Long, PoHeader> fetchPoHeaders(Set<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyMap();
        try {
            List<PoHeader> list = poHeaderRepository.findByIdIn(ids);
            return list.stream().collect(Collectors.toMap(PoHeader::getId, java.util.function.Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin PO header", e);
            return Collections.emptyMap();
        }
    }
}