package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.PurTypeDTO;
import com.xdp.po.dto.response.report.ExecutePurchaseReportResponse;
import com.xdp.po.model.GrTransaction;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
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

    public List<ExecutePurchaseReportResponse> getReport(RequestContext context) {
        Long companyId = context.getCompanyId();

        // 1. Lấy tất cả đơn hàng (po_header)
        List<PoHeader> headers = poHeaderRepository.findByCompanyId(companyId);
        if (headers.isEmpty()) return Collections.emptyList();

        Map<String, PoHeader> headerByCode = headers.stream()
                .collect(Collectors.toMap(PoHeader::getCode, Function.identity()));

        Set<String> poCodes = headerByCode.keySet();
        Set<String> supplierCodes = headers.stream()
                .map(PoHeader::getSupplier).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> typeCodes = headers.stream()
                .map(PoHeader::getType).filter(Objects::nonNull).collect(Collectors.toSet());

        // 2. Lấy chi tiết đơn hàng (po_transaction) theo mã đơn
        Map<String, List<PoTransaction>> poTransByHeaderCode = fetchPoTransactions(companyId, poCodes);

        // 3. Lấy danh mục nhà cung cấp
        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);

        // 4. Lấy danh mục loại đơn
        Map<String, PurTypeDTO> purTypeMap = purchaseRequisitionReportService.fetchPurTypes(companyId, typeCodes);

        // 5. Lấy danh sách kho và đơn vị tính
        Set<String> warehouseCodes = poTransByHeaderCode.values().stream()
                .flatMap(List::stream)
                .map(PoTransaction::getWarehouseCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, WarehouseDTO> warehouseMap = purchaseRequisitionReportService.fetchWarehouses(context, warehouseCodes);
        Map<String, String> unitNameMap = purchaseRequisitionReportService.fetchUnits(companyId); // Mã -> tên

        // 6. Lấy tất cả chứng từ nhập (GR) theo mã đơn
        List<GrTransaction> grList = grTransactionRepository.findByCompanyIdAndRefHeaderCodeIn(companyId, poCodes);
        // Tạo map: (refHeader, refCode) -> danh sách GrTransaction
        Map<String, Map<String, List<GrTransaction>>> grMap = new HashMap<>();
        for (GrTransaction gr : grList) {
            grMap.computeIfAbsent(gr.getRefHeaderCode(), k -> new HashMap<>())
                    .computeIfAbsent(gr.getRefCode(), k -> new ArrayList<>())
                    .add(gr);
        }

        // 7. Duyệt từng dòng po_transaction và tạo DTO (mỗi GR một dòng)
        List<ExecutePurchaseReportResponse> result = new ArrayList<>();

        for (Map.Entry<String, List<PoTransaction>> entry : poTransByHeaderCode.entrySet()) {
            String poCode = entry.getKey();
            PoHeader header = headerByCode.get(poCode);
            if (header == null) continue;

            // Thông tin chung của đơn hàng
            String tenNhaCungCap = Optional.ofNullable(vendorMap.get(header.getSupplier()))
                    .map(VendorDTO::getNameViPri).orElse(null);
            String tenLoaiDon = Optional.ofNullable(purTypeMap.get(header.getType()))
                    .map(PurTypeDTO::getName).orElse(null);
            String tenCurrency = unitNameMap.get(header.getCurrency()); // Giống join sai của query: lấy tên unit từ currency
            String trangThai = purchaseRequisitionReportService.mapStatus(header.getStatus());
            BigDecimal tyGia = header.getExchangeRate() != null ? BigDecimal.valueOf(header.getExchangeRate()) : BigDecimal.ZERO;

            for (PoTransaction trans : entry.getValue()) {
                String transCode = trans.getCode();
                BigDecimal soLuongYc = BigDecimal.valueOf(trans.getQuantity());
                String tenKho = Optional.ofNullable(warehouseMap.get(trans.getWarehouseCode()))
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
                            trans.getItemCode(),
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
                        BigDecimal daNhap = BigDecimal.valueOf(gr.getQuantity());
                        BigDecimal conLai = soLuongYc.subtract(daNhap);
                        result.add(new ExecutePurchaseReportResponse(
                                header.getOrderDate(),
                                poCode,
                                tenLoaiDon,
                                tenNhaCungCap,
                                tenCurrency,
                                tyGia,
                                trans.getItemCode(),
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

        // 8. Sắp xếp giống query: theo ngày đặt hàng, mã đơn
        result.sort(Comparator.comparing(ExecutePurchaseReportResponse::getOrderDate)
                .thenComparing(ExecutePurchaseReportResponse::getPurchaseCode));
        return result;
    }

    /**
     * Lấy danh sách PoTransaction theo danh sách mã đơn, trả về Map<headerCode, List<PoTransaction>>
     */
    public Map<String, List<PoTransaction>> fetchPoTransactions(Long companyId, Set<String> headerCodes) {
        if (headerCodes.isEmpty()) return Collections.emptyMap();
        try {
            // Giả sử phương thức repository đã join và trả về PoTransaction với trường headerCode
            List<PoTransaction> list = poTransactionRepo.findByHeaderCodeInAndCompanyId(headerCodes, companyId);
            return list.stream().collect(Collectors.groupingBy(PoTransaction::getHeaderCode));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin PO tham chiếu", e);
            return Collections.emptyMap();
        }
    }
}