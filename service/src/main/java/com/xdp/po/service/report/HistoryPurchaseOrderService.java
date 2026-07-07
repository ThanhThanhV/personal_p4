package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.dto.response.PurchaseOrderResponse;
import com.xdp.po.dto.search.HistoryOrderReportSearch;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PurType;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PurTypeRepo;
import com.xdp.po.service.external.ExecuteCrmMdService;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class HistoryPurchaseOrderService {

    final PoHeaderRepo poHeaderRepository;
    final PoTransactionRepo poTransactionRepository;
    final PurTypeRepo purTypeRepository;

    // Các service/client cần thiết
    final ExecuteCrmMdService executeCrmMdService;
    final UnitSharedService unitSharedService;
    final SharedWarehouseAPI warehouseClient;

    public List<PurchaseOrderResponse> getHistoryOrder(RequestContext context, HistoryOrderReportSearch search) {
        // 1. Lấy PoHeader của công ty, áp dụng bộ lọc: từ ngày, đến ngày, nhà cung cấp,
        // loại tiền, loại đơn mua hàng, trạng thái đơn (đẩy filter xuống query)
        Set<String> supplierCodeFilter = CollectionUtils.isEmpty(search.getSupplierCodes())
                ? Set.of("#") : search.getSupplierCodes();
        Set<String> currencyFilter = CollectionUtils.isEmpty(search.getCurrencies())
                ? Set.of("#") : search.getCurrencies();
        Set<String> typeFilter = CollectionUtils.isEmpty(search.getTypes())
                ? Set.of("#") : search.getTypes();
        Set<Integer> statusFilter = CollectionUtils.isEmpty(search.getStatuses())
                ? Set.of(-1) : search.getStatuses();
        Set<String> warehouseCodeFilter = CollectionUtils.isEmpty(search.getWarehouseCodes())
                ? Set.of("#") : search.getWarehouseCodes();
        Set<String> itemCodeFilter = CollectionUtils.isEmpty(search.getItemCodes())
                ? Set.of("#") : search.getItemCodes();

        List<PoHeader> headers = poHeaderRepository.searchHistoryOrder(
                context.getCompanyId(),
                search.getFromDate(),
                search.getToDate(),
                supplierCodeFilter,
                currencyFilter,
                typeFilter,
                statusFilter
        );
        if (headers.isEmpty()) return Collections.emptyList();

        // 2. Gom các headerId để lấy transactions, áp dụng bộ lọc: kho, hàng hóa
        List<Long> headerIds = headers.stream().map(PoHeader::getId).collect(Collectors.toList());
        List<PoTransaction> transactions = poTransactionRepository.findByHeaderIdInAndCompanyId(headerIds, context.getCompanyId()).stream()
                .filter(t -> warehouseCodeFilter.contains("#") || warehouseCodeFilter.contains(t.getWarehouseCode()))
                .filter(t -> itemCodeFilter.contains("#") || itemCodeFilter.contains(t.getItemCode()))
                .collect(Collectors.toList());

        // 3. Tạo Map để tra cứu nhanh transaction theo headerId
        Map<Long, List<PoTransaction>> transByHeaderId = transactions.stream()
                .collect(Collectors.groupingBy(PoTransaction::getHeaderId));

        // Chỉ giữ lại các header còn dòng hàng hóa sau khi lọc theo kho
        headers = headers.stream()
                .filter(h -> transByHeaderId.containsKey(h.getId()))
                .collect(Collectors.toList());
        if (headers.isEmpty()) return Collections.emptyList();

        // 4. Gom tất cả các mã cần lấy thông tin danh mục
        Set<String> typeCodes = headers.stream().map(PoHeader::getType).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> supplierCodes = headers.stream().map(PoHeader::getSupplier).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> warehouseCodes = transactions.stream().map(PoTransaction::getWarehouseCode).filter(Objects::nonNull).collect(Collectors.toSet());

        // 5. Gọi các service để lấy Map danh mục
        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);
        Map<String, String> unitMap = fetchUnits(context.getCompanyId()); // Map<code, tên> cho tất cả unit (kể cả tiền tệ)
        Map<String, WarehouseDTO> warehouseMap = fetchWarehouses(context, warehouseCodes);
        Map<String, PurType> purTypeMap = fetchPurTypes(context.getCompanyId(), typeCodes);

        // 6. Duyệt headers và transactions để tạo DTO
        List<PurchaseOrderResponse> result = new ArrayList<>();
        for (PoHeader header : headers) {
            // Lấy tên loại đơn
            String typeName = Optional.ofNullable(purTypeMap.get(header.getType()))
                    .map(PurType::getName).orElse("");

            // Lấy tên nhà cung cấp
            String supplierName = Optional.ofNullable(vendorMap.get(header.getSupplier()))
                    .map(VendorDTO::getNameViPri).orElse("");

            // Lấy tên loại tiền tệ
            String currencyName = unitMap.getOrDefault(header.getCurrency(), "");

            // Xử lý trạng thái
            String trangThai = mapStatus(header.getStatus());

            List<PoTransaction> transList = transByHeaderId.getOrDefault(header.getId(), Collections.emptyList());
            for (PoTransaction trans : transList) {
                PurchaseOrderResponse dto = new PurchaseOrderResponse();
                dto.setOrderDate(header.getOrderDate());
                dto.setOrderCode(header.getCode());
                dto.setOrderType(typeName);
                dto.setVendorName(supplierName);
                dto.setCurrency(currencyName);
                dto.setExchangeRate(header.getExchangeRate());

                dto.setItemCode(trans.getItemCode());
                dto.setItemName(trans.getItemName());

                // Tên kho
                String warehouseName = Optional.ofNullable(warehouseMap.get(trans.getWarehouseCode()))
                        .map(WarehouseDTO::getName).orElse("");
                dto.setWarehouseName(warehouseName);

                // Đơn vị tính
                String unitName = unitMap.getOrDefault(trans.getUnit(), "");
                dto.setUnit(unitName);

                dto.setQuantity(trans.getQuantity());
                dto.setUnitPrice(trans.getUnitCost());
                dto.setAmount(trans.getTotalAmount());

                // Tính thành tiền sau quy đổi
                BigDecimal exchangeRate = header.getExchangeRate();
                BigDecimal thanhTienQD = trans.getTotalAmount().multiply(exchangeRate);
                dto.setAmountAfterConversion(thanhTienQD);

                dto.setTaxRate(trans.getTaxRate());
                dto.setTaxAmount(trans.getTaxAmount());
                dto.setAmountAfterTax(trans.getTotalAmountAfterTax());

                dto.setDiscountPercent(trans.getDiscountPercent());
                dto.setDiscount(trans.getDiscount());
                dto.setFinalUnitCost(trans.getFinalUnitCost());

                dto.setPrHeaderCode(trans.getRefHeaderCode());

                dto.setStatus(trangThai);

                result.add(dto);
            }
        }

        // Sắp xếp kết quả theo ngày và mã (giống SQL)
        result.sort(Comparator.comparing(PurchaseOrderResponse::getOrderDate)
                .thenComparing(PurchaseOrderResponse::getOrderCode));

        return result;
    }

    private Map<String, String> fetchUnits(Long companyId) {
        try {
            List<UnitInfo> units = unitSharedService.getAllUnitInfoByCompany(companyId, null, 1);
            return units.stream()
                    .collect(Collectors.toMap(UnitInfo::getCode, UnitInfo::getName, (v1, v2) -> v1));
        } catch (Exception e) {
            log.error("Không thể lấy danh sách đơn vị tính", e);
            return Collections.emptyMap();
        }
    }

    private Map<String, WarehouseDTO> fetchWarehouses(RequestContext context, Set<String> codes) {
        if (codes.isEmpty()) return Collections.emptyMap();
        try {
            List<WarehouseDTO> list = warehouseClient.getByCodes(context, codes);
            return list.stream().collect(Collectors.toMap(WarehouseDTO::getCode, Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin kho", e);
            return Collections.emptyMap();
        }
    }

    private Map<String, PurType> fetchPurTypes(Long companyId, Set<String> codes) {
        if (codes.isEmpty()) return Collections.emptyMap();
        try {
            List<PurType> list = purTypeRepository.findByCodeInAndCompanyId(new ArrayList<>(codes), companyId);
            return list.stream().collect(Collectors.toMap(PurType::getCode, Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin loại yêu cầu", e);
            return Collections.emptyMap();
        }
    }

    private String mapStatus(Integer status) {
        if (status == null) return "";
        switch (status) {
            case 1:
                return "Đã phê duyệt";
            case 2:
                return "Chờ phê duyệt";
            case 3:
                return "Từ chối";
            case 4:
                return "Hủy bỏ";
            case 5:
                return "Khởi tạo";
            default:
                return "Không xác định";
        }
    }
}