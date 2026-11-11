package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.ItemDTO;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.dto.WarehouseDTO;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.dto.HistoryOrderReportRowDTO;
import com.xdp.po.dto.response.PurchaseOrderResponse;
import com.xdp.po.dto.search.ReportSearch;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PurType;
import com.xdp.po.repository.PoHeaderRepo;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PurTypeRepo;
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
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class HistoryPurchaseOrderService {
    private static final Set<String> DEFAULT_STRING_SET = Set.of("#");
    private static final Set<Long> DEFAULT_LONG_SET = Set.of(-1L);
    private static final Set<Integer> DEFAULT_INT_SET = Set.of(-1);
    private static final ZoneId ZONE_VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private static <T> Set<T> orDefault(Set<T> values, Set<T> defaultValues) {
        return (values == null || values.isEmpty()) ? defaultValues : values;
    }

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

    final PoHeaderRepo poHeaderRepository;
    final PoTransactionRepo poTransactionRepository;
    final PurTypeRepo purTypeRepository;

    // Các service/client cần thiết
    final ExecuteCrmMdService executeCrmMdService;
    final UnitSharedService unitSharedService;
    final MdPoCatalog mdCatalog;
    final EntityReferenceResolver entityReferenceResolver;

    public List<PurchaseOrderResponse> getHistoryOrder(RequestContext context, ReportSearch search) {
        Long companyId = context.getCompanyId();

        Set<Long> warehouseIds = ObjectUtils.isEmpty(search.getWarehouseIds())
                ? Set.of(-1L)
                : new HashSet<>(search.getWarehouseIds());

        Set<Long> itemIds = ObjectUtils.isEmpty(search.getItemIds())
                ? Set.of(-1L)
                : new HashSet<>(search.getItemIds());

        // 1. Lấy PoHeader của công ty, áp dụng bộ lọc: từ ngày, đến ngày, nhà cung cấp,
        // loại tiền, loại đơn mua hàng, trạng thái đơn, kho lưu trữ (đẩy toàn bộ filter xuống query).
        // Sắp xếp theo orderDate, code ngay trong query.
        List<PoHeader> headers = poHeaderRepository.searchHistoryOrder(
                companyId,
                orDefaultFromDate(search.getFromDate()),
                orDefaultToDate(search.getToDate()),
                orDefault(search.getVendorCodes(), DEFAULT_STRING_SET),
                orDefault(search.getCurrencyCodes(), DEFAULT_STRING_SET),
                orDefault(search.getTypes(), DEFAULT_STRING_SET),
                orDefault(search.getStatuses(), DEFAULT_INT_SET),
                warehouseIds,
                itemIds
        );
        if (headers.isEmpty()) return Collections.emptyList();

        // 2. Gom các headerId để lấy transactions, áp dụng bộ lọc: kho (đẩy xuống query)
        Set<Long> headerIds = headers.stream().map(PoHeader::getId).collect(Collectors.toSet());
        List<PoTransaction> transactions = poTransactionRepository.searchForHistoryOrderReport(
                companyId, headerIds, warehouseIds, itemIds);

        Map<Long, ItemDTO> itemsById = entityReferenceResolver.getItemsMapByIds(context,
                transactions.stream().map(PoTransaction::getItemId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, WarehouseDTO> warehousesById = entityReferenceResolver.getWarehousesMapByIds(context,
                transactions.stream().map(PoTransaction::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet()));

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
        Set<String> warehouseCodes = warehousesById.values().stream().map(WarehouseDTO::getCode).collect(Collectors.toSet());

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
            String supplierCode = header.getSupplier();
            String supplierName = Optional.ofNullable(vendorMap.get(supplierCode))
                    .map(VendorDTO::getNameViPri).orElse("");

            // Lấy tên loại tiền tệ
            String currencyName = unitMap.getOrDefault(header.getCurrency(), "");

            // Xử lý trạng thái
            String trangThai = mapStatus(header.getStatus());

            List<PoTransaction> transList = transByHeaderId.getOrDefault(header.getId(), Collections.emptyList());
            for (PoTransaction trans : transList) {
                String warehouseName = Optional.ofNullable(warehousesById.get(trans.getWarehouseId()))
                        .map(WarehouseDTO::getName).orElse("");
                String unitName = unitMap.getOrDefault(trans.getUnit(), "");

                result.add(buildResponse(
                        header.getOrderDate(), header.getCode(), typeName, supplierCode, supplierName, currencyName,
                        header.getExchangeRate(), trangThai,
                        Optional.ofNullable(itemsById.get(trans.getItemId())).map(ItemDTO::getCode).orElse(null), trans.getItemName(), warehouseName, unitName,
                        trans.getQuantity(), trans.getUnitCost(), trans.getTotalAmount(),
                        trans.getTaxRate(), trans.getTaxAmount(), trans.getTotalAmountAfterTax(),
                        trans.getDiscountPercent(), trans.getDiscount(), trans.getFinalUnitCost(),
                        trans.getRefHeaderCode()
                ));
            }
        }

        return result;
    }

    // Bản phân trang: phân trang thật ở DB (query gộp PoHeader INNER JOIN PoTransaction), chỉ enrich
    // nhà cung cấp/loại đơn/kho/đơn vị tính cho đúng các dòng của trang hiện tại.
    public Page<PurchaseOrderResponse> getHistoryOrder(RequestContext context, ReportSearch search, Pageable pageable) {
        Long companyId = context.getCompanyId();

        Set<Long> warehouseIds = ObjectUtils.isEmpty(search.getWarehouseIds())
                ? Set.of(-1L)
                : new HashSet<>(search.getWarehouseIds());

        Set<Long> itemIds = ObjectUtils.isEmpty(search.getItemIds())
                ? Set.of(-1L)
                : new HashSet<>(search.getItemIds());

        Page<HistoryOrderReportRowDTO> rows = poTransactionRepository.searchHistoryOrderReportRows(
                companyId,
                orDefaultFromDate(search.getFromDate()),
                orDefaultToDate(search.getToDate()),
                orDefault(search.getVendorCodes(), DEFAULT_STRING_SET),
                orDefault(search.getCurrencyCodes(), DEFAULT_STRING_SET),
                orDefault(search.getTypes(), DEFAULT_STRING_SET),
                orDefault(search.getStatuses(), DEFAULT_INT_SET),
                warehouseIds,
                itemIds,
                pageable
        );
        if (rows.isEmpty()) return Page.empty(pageable);

        List<HistoryOrderReportRowDTO> content = rows.getContent();
        entityReferenceResolver.resolveHistoryOrderReportRows(context, content);

        Set<String> typeCodes = content.stream()
                .map(HistoryOrderReportRowDTO::getTypeCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> supplierCodes = content.stream()
                .map(HistoryOrderReportRowDTO::getSupplierCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> warehouseCodes = content.stream()
                .map(HistoryOrderReportRowDTO::getWarehouseCode).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);
        Map<String, String> unitMap = fetchUnits(companyId);
        Map<String, WarehouseDTO> warehouseMap = fetchWarehouses(context, warehouseCodes);
        Map<String, PurType> purTypeMap = fetchPurTypes(companyId, typeCodes);

        return rows.map(row -> {
            String typeName = Optional.ofNullable(purTypeMap.get(row.getTypeCode()))
                    .map(PurType::getName).orElse("");
            String supplierCode = row.getSupplierCode();
            String supplierName = Optional.ofNullable(vendorMap.get(supplierCode))
                    .map(VendorDTO::getNameViPri).orElse("");
            String currencyName = unitMap.getOrDefault(row.getCurrency(), "");
            String warehouseName = Optional.ofNullable(warehouseMap.get(row.getWarehouseCode()))
                    .map(WarehouseDTO::getName).orElse("");
            String unitName = unitMap.getOrDefault(row.getUnit(), "");
            String statusText = mapStatus(row.getStatus());

            return buildResponse(
                    row.getOrderDate(), row.getOrderCode(), typeName, supplierCode, supplierName, currencyName,
                    row.getExchangeRate(), statusText,
                    row.getItemCode(), row.getItemName(), warehouseName, unitName,
                    row.getQuantity(), row.getUnitCost(), row.getTotalAmount(),
                    row.getTaxRate(), row.getTaxAmount(), row.getTotalAmountAfterTax(),
                    row.getDiscountPercent(), row.getDiscount(), row.getFinalUnitCost(),
                    row.getRefHeaderCode()
            );
        });
    }

    // Dùng chung cho cả 2 nguồn: header+transaction entity (List) và row DTO đã flatten (Page)
    private PurchaseOrderResponse buildResponse(Instant orderDate, String orderCode, String typeName, String vendorCode, String supplierName,
                                                String currencyName, BigDecimal exchangeRateValue, String statusText,
                                                String itemCode, String itemName, String warehouseName, String unitName,
                                                BigDecimal quantity, BigDecimal unitCost, BigDecimal totalAmount,
                                                BigDecimal taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
                                                BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                                                String refHeaderCode) {
        PurchaseOrderResponse dto = new PurchaseOrderResponse();
        dto.setOrderDate(orderDate);
        dto.setOrderCode(orderCode);
        dto.setOrderType(typeName);
        dto.setVendorCode(vendorCode);
        dto.setVendorName(supplierName);
        dto.setCurrency(currencyName);
        dto.setExchangeRate(exchangeRateValue);

        dto.setItemCode(itemCode);
        dto.setItemName(itemName);
        dto.setWarehouseName(warehouseName);
        dto.setUnit(unitName);

        dto.setQuantity(quantity);
        dto.setUnitPrice(unitCost);
        BigDecimal amount = totalAmount != null ? totalAmount : BigDecimal.ZERO;
        dto.setAmount(amount);
        dto.setAmountAfterConversion(amount.multiply(exchangeRateValue));

        dto.setTaxRate(taxRate != null ? taxRate : BigDecimal.ZERO);
        dto.setTaxAmount(taxAmount);
        dto.setAmountAfterTax(totalAmountAfterTax);

        dto.setDiscountPercent(discountPercent);
        dto.setDiscount(discount);
        dto.setFinalUnitCost(finalUnitCost);

        dto.setPrHeaderCode(refHeaderCode);
        dto.setStatus(statusText);

        return dto;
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
            return mdCatalog.warehousesByCodes(context, codes);
        } catch (Exception e) {
            log.error("Không thể lấy thông tin kho", e);
            return Collections.emptyMap();
        }
    }

    private Map<String, PurType> fetchPurTypes(Long companyId, Set<String> codes) {
        if (codes.isEmpty()) return Collections.emptyMap();
        try {
            Map<String, com.xdp.md.sdk.dto.CategoryDetailsDTO> mdMap = mdCatalog.purTypesByCodes(RequestContext.of(companyId, "system"), codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                Map<String, PurType> result = new HashMap<>();
                mdMap.forEach((k, v) -> {
                    if (v != null) {
                        PurType pt = new PurType();
                        pt.setId(v.getId());
                        pt.setCompanyId(companyId);
                        pt.setCode(v.getCode());
                        pt.setName(v.getName());
                        pt.setDescription(v.getDescription());
                        pt.setStatus(v.getStatus());
                        result.put(k, pt);
                    }
                });
                return result;
            }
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
