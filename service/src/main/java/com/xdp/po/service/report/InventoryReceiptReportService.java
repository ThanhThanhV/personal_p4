package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.po.dto.InventoryReceiptReportRowDTO;
import com.xdp.po.dto.md.TransactionTypeDTO;
import com.xdp.po.dto.response.InventoryReceiptReportResponse;
import com.xdp.po.dto.search.ReportSearch;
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
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.SiteDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import com.xdp.scm_inv.sdk.utils.UnitConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryReceiptReportService {

    private static final Set<Long> DEFAULT_ID_FILTER = Set.of(-1L);
    private static final Set<String> DEFAULT_STRING_FILTER = Set.of("#");
    private static final Set<Integer> DEFAULT_STATUS_FILTER = Set.of(-1);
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

    final GrHeaderRepo grHeaderRepository;
    final GrTransactionRepo grTransactionRepository;
    final PoTransactionRepo poTransactionRepository;
    final PoHeaderRepo poHeaderRepository;
    final ExecuteCrmMdService executeCrmMdService;
    final MasterDataService masterDataService;
    final PurchaseRequisitionReportService purchaseRequisitionReportService;
    final com.xdp.scm_inv.sdk.client.ItemClient itemClient;
    final EntityReferenceResolver entityReferenceResolver;
    final SharedItemAPI sharedItemAPI;

    public List<InventoryReceiptReportResponse> report(RequestContext context, ReportSearch request) {
        Long companyId = context.getCompanyId();
        ReportSearch search = request != null ? request : new ReportSearch();

        // 2. Lấy phiếu nhập (GR) của công ty trong khoảng thời gian, đẩy filter xuống query
        List<GrHeader> grHeaders = grHeaderRepository.searchForInventoryReceiptReport(
                companyId,
                orDefaultFromDate(search.getFromDate()),
                orDefaultToDate(search.getToDate()),
                orDefault(search.getStatuses(), DEFAULT_STATUS_FILTER),
                orDefault(search.getTypes(), DEFAULT_STRING_FILTER),
                orDefault(search.getVendorCodes(), DEFAULT_STRING_FILTER),
                orDefault(search.getCurrencyCodes(), DEFAULT_STRING_FILTER));
        if (grHeaders.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> grHeaderIds = grHeaders.stream().map(GrHeader::getId).collect(Collectors.toSet());

        // 3. Lấy chi tiết giao dịch nhập, đẩy filter (hàng hóa, kho) xuống query.
        Set<Long> itemIds = CollectionUtils.isEmpty(search.getItemIds()) ? DEFAULT_ID_FILTER : new HashSet<>(search.getItemIds());
        Set<Long> warehouseIds = CollectionUtils.isEmpty(search.getWarehouseIds()) ? DEFAULT_ID_FILTER : new HashSet<>(search.getWarehouseIds());
        if (itemIds.isEmpty() || warehouseIds.isEmpty()) return Collections.emptyList();
        List<GrTransaction> grTransactions = grTransactionRepository.findByCompanyIdAndHeaderIdInAndItemIdInAndWarehouseIdIn(
                companyId, grHeaderIds, itemIds, warehouseIds);
        if (grTransactions.isEmpty()) {
            return Collections.emptyList();
        }

        // Gom nhóm theo headerId 1 lần duy nhất, tránh quét tuyến tính lặp lại trong vòng lặp bên dưới
        Map<Long, List<GrTransaction>> grTransByHeaderId = grTransactions.stream()
                .collect(Collectors.groupingBy(GrTransaction::getHeaderId));

        // 4. Lấy thông tin danh mục
        // 4a. Item
        Map<Long, ItemDTO> itemsById = entityReferenceResolver.getItemsMapByIds(context,
                grTransactions.stream().map(GrTransaction::getItemId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, WarehouseDTO> warehousesById = entityReferenceResolver.getWarehousesMapByIds(context,
                grTransactions.stream().map(GrTransaction::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Set<String> itemCodes = itemsById.values().stream().map(ItemDTO::getCode).collect(Collectors.toSet());
        Map<String, ItemDTO> itemMap = purchaseRequisitionReportService.fetchItems(context, itemCodes);
        Map<String, ItemDTO> scmItemMap = Collections.emptyMap();
        if (!itemCodes.isEmpty()) {
            try {
                scmItemMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        sharedItemAPI.getMapByCodes(context, itemCodes));
            } catch (Exception e) {
                log.error("Không thể lấy thông tin Item từ scm-inv SDK", e);
            }
        }

        // 4b. Warehouse
        Set<String> warehouseCodes = warehousesById.values().stream().map(WarehouseDTO::getCode).collect(Collectors.toSet());
        Map<String, WarehouseDTO> warehouseMap = purchaseRequisitionReportService.fetchWarehouses(context, warehouseCodes);

        // 4c. Unit (dùng cho cả đơn vị tính và loại tiền)
        Map<String, String> unitNameMap = purchaseRequisitionReportService.fetchUnits(companyId);

        // 4d. PO transaction: match theo refId (khóa chính PoTransaction.id), không phải refCode (chuỗi, không có
        // ràng buộc unique) → mỗi GrTransaction chỉ khớp đúng 1 PoTransaction, không thể fan-out do trùng mã.
        Set<Long> poTransIds = grTransactions.stream()
                .map(GrTransaction::getRefId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, PoTransaction> poTransMap = new HashMap<>();
        if (!poTransIds.isEmpty()) {
            try {
                List<PoTransaction> poTransactions = poTransactionRepository.findByCompanyIdAndIdIn(companyId, poTransIds).toList();
                poTransMap = poTransactions.stream()
                        .collect(Collectors.toMap(PoTransaction::getId, java.util.function.Function.identity()));
            } catch (Exception e) {
                log.error("Không thể lấy thông tin PO transaction", e);
            }
        }

        // 4e. PoHeader
        Set<Long> poHeaderIds = poTransMap.values().stream()
                .map(PoTransaction::getHeaderId)
                .collect(Collectors.toSet());
        Map<Long, PoHeader> poHeaderMap = fetchPoHeaders(companyId, poHeaderIds);

        // 4f. Vendor
        Set<String> supplierCodes = poHeaderMap.values().stream()
                .map(PoHeader::getSupplier)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);

        // 4g. Transaction type
        Map<String, TransactionTypeDTO> transTypeMap = masterDataService.fetchTransactionTypeList(context);
        if (transTypeMap == null) transTypeMap = Collections.emptyMap();

        // 4h. Site
        Map<Long, SiteDTO> sitesById = entityReferenceResolver.getSitesMapByIds(context,
                grTransactions.stream().map(GrTransaction::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet()));

        // 5. Duyệt từng dòng nhập để tạo DTO
        List<InventoryReceiptReportResponse> result = new ArrayList<>();

        for (GrHeader grHeader : grHeaders) {
            String trangThaiText = purchaseRequisitionReportService.mapStatus(grHeader.getStatus());
            String loaiGiaoDich = Optional.ofNullable(transTypeMap.get(grHeader.getTransCode()))
                    .map(TransactionTypeDTO::getName)
                    .orElse(null);
            String currencyName = unitNameMap.get(grHeader.getCurrency()); // lấy tên loại tiền

            List<GrTransaction> currentGrTrans = grTransByHeaderId.getOrDefault(grHeader.getId(), Collections.emptyList());

            for (GrTransaction grt : currentGrTrans) {
                ItemDTO scmItem = itemsById.get(grt.getItemId());

                PoTransaction poTrans = poTransMap.get(grt.getRefId());
                PoHeader poHeader = poTrans != null ? poHeaderMap.get(poTrans.getHeaderId()) : null;

                String vendorCode = poHeader != null ? poHeader.getSupplier() : null;
                String vendorName = Optional.ofNullable(vendorMap.get(vendorCode))
                        .map(VendorDTO::getNameViPri)
                        .orElse(null);
                String poCode = poHeader != null ? poHeader.getCode() : null;
                String referencePrCode = poTrans != null ? poTrans.getRefHeaderCode() : null;
                String siteName = Optional.ofNullable(sitesById.get(grt.getSiteId()))
                        .map(SiteDTO::getName)
                        .orElse(null);

                InventoryReceiptReportResponse dto = buildDto(
                        grHeader, grt,
                        vendorCode, vendorName, currencyName, trangThaiText, loaiGiaoDich, poCode, referencePrCode,
                        itemMap, scmItem, warehouseMap, unitNameMap, siteName);
                result.add(dto);
            }
        }

        return result;
    }

    // Bản phân trang: phân trang thật ở DB (query gộp GrHeader + GrTransaction + INNER JOIN PoTransaction/PoHeader),
    // chỉ enrich item/kho/nhà cung cấp cho đúng các dòng của trang hiện tại.
    public Page<InventoryReceiptReportResponse> report(RequestContext context, ReportSearch request, Pageable pageable) {
        Long companyId = context.getCompanyId();
        ReportSearch search = request != null ? request : new ReportSearch();

        Set<Long> itemIds = CollectionUtils.isEmpty(search.getItemIds()) ? DEFAULT_ID_FILTER : new HashSet<>(search.getItemIds());
        Set<Long> warehouseIds = CollectionUtils.isEmpty(search.getWarehouseIds()) ? DEFAULT_ID_FILTER : new HashSet<>(search.getWarehouseIds());
        if (itemIds.isEmpty() || warehouseIds.isEmpty()) return Page.empty(pageable);
        Page<InventoryReceiptReportRowDTO> rows = grHeaderRepository.searchInventoryReceiptReportRows(
                companyId,
                orDefaultFromDate(search.getFromDate()),
                orDefaultToDate(search.getToDate()),
                orDefault(search.getStatuses(), DEFAULT_STATUS_FILTER),
                orDefault(search.getTypes(), DEFAULT_STRING_FILTER),
                orDefault(search.getVendorCodes(), DEFAULT_STRING_FILTER),
                orDefault(search.getCurrencyCodes(), DEFAULT_STRING_FILTER),
                itemIds,
                warehouseIds,
                pageable);
        if (rows.isEmpty()) {
            return Page.empty(pageable);
        }

        List<InventoryReceiptReportRowDTO> content = rows.getContent();
        Map<Long, ItemDTO> itemsById = entityReferenceResolver.getItemsMapByIds(context,
                content.stream().map(InventoryReceiptReportRowDTO::getItemId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, WarehouseDTO> warehousesById = entityReferenceResolver.getWarehousesMapByIds(context,
                content.stream().map(InventoryReceiptReportRowDTO::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet()));
        content.forEach(row -> {
            ItemDTO item = itemsById.get(row.getItemId());
            if (item != null) row.setItemCode(item.getCode());
            WarehouseDTO warehouse = warehousesById.get(row.getWarehouseId());
            if (warehouse != null) row.setWarehouseCode(warehouse.getCode());
        });

        Set<String> itemCodes = content.stream()
                .map(InventoryReceiptReportRowDTO::getItemCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, ItemDTO> itemMap = purchaseRequisitionReportService.fetchItems(context, itemCodes);
        Map<String, ItemDTO> scmItemMap = Collections.emptyMap();
        if (!itemCodes.isEmpty()) {
            try {
                scmItemMap = com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                        sharedItemAPI.getMapByCodes(context, itemCodes));
            } catch (Exception e) {
                log.error("Không thể lấy thông tin Item từ scm-inv SDK", e);
            }
        }

        Set<String> warehouseCodes = content.stream()
                .map(InventoryReceiptReportRowDTO::getWarehouseCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, WarehouseDTO> warehouseMap = purchaseRequisitionReportService.fetchWarehouses(context, warehouseCodes);

        Map<String, String> unitNameMap = purchaseRequisitionReportService.fetchUnits(companyId);

        Set<String> supplierCodes = content.stream()
                .map(InventoryReceiptReportRowDTO::getVendorCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, VendorDTO> vendorMap = executeCrmMdService.getVendorByMap(context, supplierCodes);

        Map<String, TransactionTypeDTO> transTypeMap = masterDataService.fetchTransactionTypeList(context);
        Map<String, TransactionTypeDTO> finalTransTypeMap = transTypeMap != null ? transTypeMap : Collections.emptyMap();
        Map<String, ItemDTO> finalScmItemMap = scmItemMap;

        Map<Long, SiteDTO> sitesById = entityReferenceResolver.getSitesMapByIds(context,
                content.stream().map(InventoryReceiptReportRowDTO::getSiteId).filter(Objects::nonNull).collect(Collectors.toSet()));

        return rows.map(row -> {
            String vendorName = Optional.ofNullable(vendorMap.get(row.getVendorCode()))
                    .map(VendorDTO::getNameViPri).orElse(null);
            String currencyName = unitNameMap.get(row.getCurrency());
            String trangThaiText = purchaseRequisitionReportService.mapStatus(row.getStatus());
            String loaiGiaoDich = Optional.ofNullable(finalTransTypeMap.get(row.getTransCode()))
                    .map(TransactionTypeDTO::getName).orElse(null);
            ItemDTO scmItem = finalScmItemMap.get(row.getItemCode());
            String siteName = Optional.ofNullable(sitesById.get(row.getSiteId()))
                    .map(SiteDTO::getName).orElse(null);

            return buildDtoFromRow(row, row.getVendorCode(), vendorName, currencyName, trangThaiText, loaiGiaoDich,
                    itemMap, scmItem, warehouseMap, unitNameMap, siteName);
        });
    }

    private static Date startOfCurrentYear() {
        Calendar cal = Calendar.getInstance();
        cal.set(cal.get(Calendar.YEAR), Calendar.JANUARY, 1, 0, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    private static Date endOfCurrentYear() {
        Calendar cal = Calendar.getInstance();
        cal.set(cal.get(Calendar.YEAR), Calendar.DECEMBER, 31, 23, 59, 59);
        cal.set(Calendar.MILLISECOND, 999);
        return cal.getTime();
    }

    private InventoryReceiptReportResponse buildDto(GrHeader grHeader,
                                                    GrTransaction grt,
                                                    String supplierCode,
                                                    String vendorName,
                                                    String currencyName,
                                                    String trangThaiText,
                                                    String loaiGiaoDich,
                                                    String poCode,
                                                    String referencePrCode,
                                                    Map<String, ItemDTO> itemMap,
                                                    ItemDTO scmItem,
                                                    Map<String, WarehouseDTO> warehouseMap,
                                                    Map<String, String> unitNameMap,
                                                    String siteName) {
        InventoryReceiptReportResponse dto = new InventoryReceiptReportResponse();

        dto.setTransactionDate(grHeader.getTransDate());
        dto.setReceiptCode(grHeader.getCode());
        dto.setSupplierCode(supplierCode);
        dto.setSupplierName(vendorName);
        dto.setCurrency(currencyName);
        dto.setExchangeRate(grHeader.getExchangeRate() != null ? grHeader.getExchangeRate() : BigDecimal.ZERO);

        String itemCode = scmItem != null ? scmItem.getCode() : null;
        String warehouseCode = warehouseMap.values().stream()
                .filter(warehouse -> Objects.equals(warehouse.getId(), grt.getWarehouseId()))
                .map(WarehouseDTO::getCode).findFirst().orElse(null);
        applyPurchaseInfo(dto, itemCode, grt.getItemName(), warehouseCode, grt.getUnit(),
                grt.getUnitCost(), grt.getQuantity(), grt.getTotalAmount(),
                itemMap, scmItem, warehouseMap, unitNameMap);

        dto.setDocumentDate(grHeader.getDocumentDate());

        applyDiscountTaxInfo(dto, grt.getDiscountPercent(), grt.getDiscount(), grt.getFinalUnitCost(),
                grt.getTotalAmount(), grt.getTaxAmount(), grt.getTotalAmountAfterTax(), grHeader.getReceiver());

        dto.setStatus(trangThaiText);
        dto.setTransactionType(loaiGiaoDich);
        dto.setReferencePoCode(poCode);
        dto.setReferencePrCode(referencePrCode);
        dto.setTransaction(grHeader.getTransaction());
        dto.setSiteName(siteName);

        return dto;
    }

    private InventoryReceiptReportResponse buildDtoFromRow(InventoryReceiptReportRowDTO row,
                                                           String supplierCode,
                                                           String vendorName,
                                                           String currencyName,
                                                           String trangThaiText,
                                                           String loaiGiaoDich,
                                                           Map<String, ItemDTO> itemMap,
                                                           ItemDTO scmItem,
                                                           Map<String, WarehouseDTO> warehouseMap,
                                                           Map<String, String> unitNameMap,
                                                           String siteName) {
        InventoryReceiptReportResponse dto = new InventoryReceiptReportResponse();

        dto.setTransactionDate(row.getTransactionDate());
        dto.setReceiptCode(row.getReceiptCode());
        dto.setSupplierCode(supplierCode);
        dto.setSupplierName(vendorName);
        dto.setCurrency(currencyName);
        dto.setExchangeRate(row.getExchangeRate() != null ? row.getExchangeRate() : BigDecimal.ZERO);

        applyPurchaseInfo(dto, row.getItemCode(), row.getItemName(), row.getWarehouseCode(), row.getUnit(),
                row.getPurchaseUnitPrice(), row.getPurchaseQuantity(), row.getPurchaseTotalAmount(),
                itemMap, scmItem, warehouseMap, unitNameMap);

        dto.setDocumentDate(row.getDocumentDate());

        applyDiscountTaxInfo(dto, row.getDiscountPercent(), row.getDiscount(), row.getFinalUnitCost(),
                row.getPurchaseTotalAmount(), row.getTaxAmount(), row.getTotalAmountAfterTax(), row.getReceiver());

        dto.setStatus(trangThaiText);
        dto.setTransactionType(loaiGiaoDich);
        dto.setReferencePoCode(row.getPoCode());
        dto.setReferencePrCode(row.getReferencePrCode());
        dto.setTransaction(row.getTransaction());
        dto.setSiteName(siteName);

        return dto;
    }

    // Set thông tin hàng hóa/kho/đơn vị tính + số lượng quy đổi (dùng chung cho cả 2 nguồn: entity và row DTO)
    private void applyPurchaseInfo(InventoryReceiptReportResponse dto,
                                   String itemCode, String fallbackItemName,
                                   String warehouseCode, String unit,
                                   BigDecimal unitCost, BigDecimal quantity, BigDecimal totalAmount,
                                   Map<String, ItemDTO> itemMap,
                                   ItemDTO scmItem,
                                   Map<String, WarehouseDTO> warehouseMap,
                                   Map<String, String> unitNameMap) {
        dto.setItemCode(itemCode);
        ItemDTO item = itemMap.get(itemCode);
        dto.setItemName(item != null ? item.getName() : fallbackItemName);
        WarehouseDTO warehouse = warehouseMap.get(warehouseCode);
        dto.setWarehouseName(warehouse != null ? warehouse.getName() : null);
        dto.setUnitOfMeasure(unitNameMap.get(unit));

        BigDecimal dgNhap = unitCost != null ? unitCost : BigDecimal.ZERO;
        BigDecimal slNhap = quantity != null ? quantity : BigDecimal.ZERO;
        BigDecimal ttNhap = totalAmount != null ? totalAmount : BigDecimal.ZERO;
        dto.setPurchaseUnitPrice(dgNhap);
        dto.setPurchaseQuantity(slNhap);

        BigDecimal convertedPurchaseQuantity = BigDecimal.ZERO;
        BigDecimal convertedPurchaseUnitPrice = BigDecimal.ZERO;
        String standardUnitOfMeasure = null;

        if (scmItem != null) {
            String baseUnitCode = scmItem.getUnit();
            if (baseUnitCode != null) {
                standardUnitOfMeasure = unitNameMap.getOrDefault(baseUnitCode, baseUnitCode);
                if (quantity != null) {
                    try {
                        Map<String, BigDecimal> exchange = UnitConverter.convertAll(scmItem, unit, quantity);
                        BigDecimal baseQty = exchange.get(baseUnitCode);
                        if (baseQty != null) {
                            convertedPurchaseQuantity = baseQty;
                        }
                    } catch (Exception e) {
                        log.error("Lỗi khi quy đổi số lượng nhập kho cho item {}", itemCode, e);
                    }
                }
            }
        }

        dto.setStandardUnitOfMeasure(standardUnitOfMeasure);
        dto.setConvertedPurchaseQuantity(convertedPurchaseQuantity);

        if (convertedPurchaseQuantity.compareTo(BigDecimal.ZERO) > 0) {
            convertedPurchaseUnitPrice = ttNhap.divide(convertedPurchaseQuantity, 6, java.math.RoundingMode.HALF_UP);
        }
        dto.setConvertedPurchaseUnitPrice(convertedPurchaseUnitPrice);
    }

    // Set thông tin chiết khấu/thuế + người nhận hàng (dùng chung cho cả 2 nguồn: entity và row DTO)
    private void applyDiscountTaxInfo(InventoryReceiptReportResponse dto,
                                      BigDecimal discountPercent, BigDecimal discount, BigDecimal finalUnitCost,
                                      BigDecimal amountBeforeTax, BigDecimal taxAmount, BigDecimal amountAfterTax,
                                      String receiver) {
        dto.setDiscountPercent(discountPercent != null ? discountPercent : BigDecimal.ZERO);
        dto.setDiscountAmount(discount != null ? discount : BigDecimal.ZERO);
        dto.setFinalUnitPrice(finalUnitCost != null ? finalUnitCost : BigDecimal.ZERO);
        dto.setAmountBeforeTax(amountBeforeTax != null ? amountBeforeTax : BigDecimal.ZERO);
        dto.setVatAmount(taxAmount != null ? taxAmount : BigDecimal.ZERO);
        dto.setAmountAfterTax(amountAfterTax != null ? amountAfterTax : BigDecimal.ZERO);
        dto.setReceiver(receiver);
    }

    private Map<Long, PoHeader> fetchPoHeaders(Long companyId, Set<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyMap();
        try {
            List<PoHeader> list = poHeaderRepository.findByCompanyIdAndIdIn(companyId, ids).toList();
            return list.stream().collect(Collectors.toMap(PoHeader::getId, java.util.function.Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin PO header", e);
            return Collections.emptyMap();
        }
    }
}
