package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.OrgDTO;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.shared.EmployeeSharedService;
import com.xdp.md.sdk.shared.ItemSharedService;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.dto.PurTypeDTO;
import com.xdp.po.dto.response.PurchaseRequisitionReportDetail;
import com.xdp.po.dto.response.PurchaseRequisitionReportGroupResponse;
import com.xdp.po.dto.search.ReportSearch;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.PurTypeRepo;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
@Transactional(readOnly = true)
public class PurchaseRequisitionReportService {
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

    private final PrHeaderRepo prHeaderRepository;
    private final PrTransactionRepo prTransactionRepository;
    private final PoTransactionRepo poTransactionRepository;
    private final PurTypeRepo purTypeRepository;
    private final EmployeeSharedService employeeClient;
    private final OrgSharedService orgClient;
    private final ItemClient itemClient;
    private final UnitSharedService unitSharedService;
    private final SharedWarehouseAPI warehouseClient;

    private Set<Long> resolveItemIds(RequestContext context, Set<String> itemCodes) {
        if (itemCodes == null || itemCodes.isEmpty() || itemCodes.contains("#")) {
            return Set.of(-1L);
        }
        return itemClient.getByCode(context, itemCodes).stream()
                .map(ItemDTO::getId)
                .collect(Collectors.toSet());
    }

    private Set<Long> resolveWarehouseIds(RequestContext context, Set<String> warehouseCodes) {
        if (warehouseCodes == null || warehouseCodes.isEmpty() || warehouseCodes.contains("#")) {
            return Set.of(-1L);
        }
        return warehouseClient.getByCodes(context, warehouseCodes).stream()
                .map(WarehouseDTO::getId)
                .collect(Collectors.toSet());
    }

    public List<PurchaseRequisitionReportGroupResponse> getPRDetails(RequestContext context, ReportSearch search) {
        Long companyId = context.getCompanyId();

        // 1. Lấy danh sách PR headers theo điều kiện lọc: keyword, fromDate, toDate, types, orgIds, empIds, creators.
        // Sắp xếp theo requestDate ngay trong query.
        List<PrHeader> headers = prHeaderRepository.searchForPurchaseRequisitionReport(
                companyId,
                search.getKeyword(),
                orDefaultFromDate(search.getFromDate()),
                orDefaultToDate(search.getToDate()),
                orDefault(search.getTypes(), DEFAULT_STRING_SET),
                orDefault(search.getOrgIds(), DEFAULT_LONG_SET),
                orDefault(search.getEmpIds(), DEFAULT_LONG_SET),
                orDefault(search.getCreators(), DEFAULT_STRING_SET),
                orDefault(search.getStatuses(), DEFAULT_INT_SET));
        if (headers.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Lấy tất cả transactions của các headers theo điều kiện lọc: kho lưu trữ, hàng hóa vật tư
        Set<String> headerCodes = headers.stream()
                .map(PrHeader::getCode)
                .collect(Collectors.toSet());

        List<PrTransaction> allTransactions = prTransactionRepository.searchForPurchaseRequisitionReport(
                companyId,
                headerCodes,
                resolveItemIds(context, search.getItemCodes()),
                resolveWarehouseIds(context, search.getWarehouseCodes()));

        Map<String, List<PrTransaction>> transactionsByHeader = allTransactions.stream()
                .collect(Collectors.groupingBy(PrTransaction::getHeaderCode));

        // Chỉ giữ lại các header còn dòng hàng hóa sau khi lọc theo kho/hàng hóa
        headers = headers.stream()
                .filter(h -> transactionsByHeader.containsKey(h.getCode()))
                .toList();
        if (headers.isEmpty()) {
            return Collections.emptyList();
        }

        // 3. Gom các ID cần tra cứu
        Set<Long> empIds = headers.stream()
                .map(PrHeader::getEmpId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<Long> orgIds = headers.stream()
                .map(PrHeader::getOrgId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<Long> itemIds = allTransactions.stream()
                .map(PrTransaction::getItemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<Long> warehouseIds = allTransactions.stream()
                .map(PrTransaction::getWarehouseId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<String> prTypes = headers.stream()
                .map(PrHeader::getType)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<String> prTransactionCodes = allTransactions.stream()
                .map(PrTransaction::getCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // 4. Gọi service tuần tự (không dùng multi-thread)
        Map<Long, Map<String, Object>> empMap = fetchEmployees(context.getCompanyId(), context.getRequester(), empIds);

        Map<Long, OrgDTO> orgMap =
                fetchOrgs(context.getCompanyId(), context.getRequester(), orgIds);

        Map<Long, ItemDTO> itemMap = itemClient.getMapByIds(context, itemIds);

        Map<String, String> unitNameMap =
                fetchUnits(context.getCompanyId());

        Map<Long, WarehouseDTO> whMap = warehouseClient.getByIds(context, warehouseIds).stream()
                .collect(Collectors.toMap(WarehouseDTO::getId, Function.identity()));

        Map<String, PurTypeDTO> typeMap =
                fetchPurTypes(context.getCompanyId(), prTypes);

        Map<String, List<PoTransaction>> poMap =
                fetchPoTransactions(context.getCompanyId(), prTransactionCodes);

        // 5. Map sang DTO, gom nhóm các dòng hàng hóa theo requestCode
        List<PurchaseRequisitionReportGroupResponse> result = new ArrayList<>();

        for (PrHeader header : headers) {
            List<PrTransaction> transactions =
                    transactionsByHeader.getOrDefault(header.getCode(), Collections.emptyList());
            if (transactions.isEmpty()) {
                continue;
            }

            PurchaseRequisitionReportGroupResponse group =
                    mapToGroupResponse(header, empMap, orgMap, typeMap);

            List<PurchaseRequisitionReportDetail> details = transactions.stream()
                    .map(trans -> mapToDetail(trans, itemMap, unitNameMap, whMap, poMap))
                    .collect(Collectors.toList());
            group.setDetails(details);

            result.add(group);
        }

        return result;
    }

    // Bản phân trang: đơn vị phân trang là PrHeader (mỗi phần tử response là 1 group lồng chi tiết bên trong,
    // không phải 1 dòng transaction), nên phân trang thẳng ở query header. Điều kiện itemIds/warehouseIds
    // được đẩy vào EXISTS trên PrTransaction để loại đúng header rỗng ngay từ query, giữ tổng số trang chính xác.
    public Page<PurchaseRequisitionReportGroupResponse> getPRDetails(RequestContext context, ReportSearch search, Pageable pageable) {
        Long companyId = context.getCompanyId();

        Page<PrHeader> headerPage = prHeaderRepository.searchForPurchaseRequisitionReportPage(
                companyId,
                search.getKeyword(),
                orDefaultFromDate(search.getFromDate()),
                orDefaultToDate(search.getToDate()),
                orDefault(search.getTypes(), DEFAULT_STRING_SET),
                orDefault(search.getOrgIds(), DEFAULT_LONG_SET),
                orDefault(search.getEmpIds(), DEFAULT_LONG_SET),
                orDefault(search.getCreators(), DEFAULT_STRING_SET),
                orDefault(search.getStatuses(), DEFAULT_INT_SET),
                resolveItemIds(context, search.getItemCodes()),
                resolveWarehouseIds(context, search.getWarehouseCodes()),
                pageable);
        if (headerPage.isEmpty()) {
            return Page.empty(pageable);
        }

        List<PrHeader> headers = headerPage.getContent();
        Set<String> headerCodes = headers.stream()
                .map(PrHeader::getCode)
                .collect(Collectors.toSet());

        List<PrTransaction> allTransactions = prTransactionRepository.searchForPurchaseRequisitionReport(
                companyId,
                headerCodes,
                resolveItemIds(context, search.getItemCodes()),
                resolveWarehouseIds(context, search.getWarehouseCodes()));

        Map<String, List<PrTransaction>> transactionsByHeader = allTransactions.stream()
                .collect(Collectors.groupingBy(PrTransaction::getHeaderCode));

        Set<Long> empIds = headers.stream()
                .map(PrHeader::getEmpId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> orgIds = headers.stream()
                .map(PrHeader::getOrgId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> itemIds = allTransactions.stream()
                .map(PrTransaction::getItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> warehouseIds = allTransactions.stream()
                .map(PrTransaction::getWarehouseId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> prTypes = headers.stream()
                .map(PrHeader::getType).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> prTransactionCodes = allTransactions.stream()
                .map(PrTransaction::getCode).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, Map<String, Object>> empMap = fetchEmployees(companyId, context.getRequester(), empIds);
        Map<Long, OrgDTO> orgMap = fetchOrgs(companyId, context.getRequester(), orgIds);
        Map<Long, ItemDTO> itemMap = itemClient.getMapByIds(context, itemIds);
        Map<String, String> unitNameMap = fetchUnits(companyId);
        Map<Long, WarehouseDTO> whMap = warehouseClient.getByIds(context, warehouseIds).stream().collect(Collectors.toMap(WarehouseDTO::getId, Function.identity()));
        Map<String, PurTypeDTO> typeMap = fetchPurTypes(companyId, prTypes);
        Map<String, List<PoTransaction>> poMap = fetchPoTransactions(companyId, prTransactionCodes);

        return headerPage.map(header -> {
            List<PrTransaction> transactions =
                    transactionsByHeader.getOrDefault(header.getCode(), Collections.emptyList());

            PurchaseRequisitionReportGroupResponse group = mapToGroupResponse(header, empMap, orgMap, typeMap);
            List<PurchaseRequisitionReportDetail> details = transactions.stream()
                    .map(trans -> mapToDetail(trans, itemMap, unitNameMap, whMap, poMap))
                    .collect(Collectors.toList());
            group.setDetails(details);

            return group;
        });
    }

    public Map<Long, Map<String, Object>> fetchEmployees(Long companyId, String uid, Set<Long> empIds) {
        if (empIds.isEmpty()) return Collections.emptyMap();
        try {
            return employeeClient.getEmpInfos(companyId, uid, empIds);
        } catch (Exception e) {
            log.error("Không thể lấy thông tin nhân viên", e);
            return Collections.emptyMap();
        }
    }

    public Map<Long, OrgDTO> fetchOrgs(Long companyId, String uid, Set<Long> orgIds) {
        if (orgIds.isEmpty()) return Collections.emptyMap();
        try {
            List<OrgDTO> orgs = orgClient.getList(companyId, uid, null, null, 1);
            return orgs.stream()
                    .filter(o -> orgIds.contains(o.getId()))
                    .collect(Collectors.toMap(OrgDTO::getId, Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy danh sách tổ chức", e);
            return Collections.emptyMap();
        }
    }

    public Map<String, ItemDTO> fetchItems(RequestContext context, Set<String> itemCodes) {
        if (itemCodes.isEmpty()) return Collections.emptyMap();
        try {
            List<ItemDTO> allItems = itemClient.getByCode(context, itemCodes);
            return allItems.stream()
                    .filter(item -> itemCodes.contains(item.getCode()))
                    .collect(Collectors.toMap(ItemDTO::getCode, Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin item", e);
            return Collections.emptyMap();
        }
    }

    public Map<String, String> fetchUnits(Long companyId) {
        try {
            List<UnitInfo> units = unitSharedService.getAllUnitInfoByCompany(companyId, null, 1);
            return units.stream()
                    .collect(Collectors.toMap(UnitInfo::getCode, UnitInfo::getName, (v1, v2) -> v1));
        } catch (Exception e) {
            log.error("Không thể lấy danh sách đơn vị tính", e);
            return Collections.emptyMap();
        }
    }

    public Map<String, WarehouseDTO> fetchWarehouses(RequestContext context, Set<String> codes) {
        if (codes.isEmpty()) return Collections.emptyMap();
        try {
            List<WarehouseDTO> list = warehouseClient.getByCodes(context, codes);
            return list.stream().collect(Collectors.toMap(WarehouseDTO::getCode, Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin kho", e);
            return Collections.emptyMap();
        }
    }

    public Map<String, PurTypeDTO> fetchPurTypes(Long companyId, Set<String> codes) {
        if (codes.isEmpty()) return Collections.emptyMap();
        try {
            List<PurTypeDTO> list = purTypeRepository.getByCodes(companyId, codes).toList();
            return list.stream().collect(Collectors.toMap(PurTypeDTO::getCode, Function.identity()));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin loại yêu cầu", e);
            return Collections.emptyMap();
        }
    }

    public Map<String, List<PoTransaction>> fetchPoTransactions(Long companyId, Set<String> refCodes) {
        if (refCodes.isEmpty()) return Collections.emptyMap();
        try {
            List<PoTransaction> list = poTransactionRepository.findByCompanyIdAndRefCodeIn(companyId, refCodes).toList();
            return list.stream().filter(po -> po.getRefCode() != null).collect(Collectors.groupingBy(PoTransaction::getRefCode));
        } catch (Exception e) {
            log.error("Không thể lấy thông tin PO tham chiếu", e);
            return Collections.emptyMap();
        }
    }

    public PurchaseRequisitionReportGroupResponse mapToGroupResponse(PrHeader header,
                                                                     Map<Long, Map<String, Object>> empMap,
                                                                     Map<Long, OrgDTO> orgMap,
                                                                     Map<String, PurTypeDTO> typeMap) {
        PurchaseRequisitionReportGroupResponse group = new PurchaseRequisitionReportGroupResponse();

        group.setRequestCode(header.getCode());
        group.setRequestDate(header.getRequestDate());

        Map<String, Object> emp = empMap.get(header.getEmpId());
        group.setRequester(emp != null ? (String) emp.get("fullName") : null);

        OrgDTO org = orgMap.get(header.getOrgId());
        group.setRequestOrg(org != null ? org.getName() : null);

        PurTypeDTO purType = typeMap.get(header.getType());
        group.setRequestType(purType != null ? purType.getName() : mapLoaiYeuCau(header.getType()));

        group.setStatus(mapStatus(header.getStatus()));

        return group;
    }

    public PurchaseRequisitionReportDetail mapToDetail(PrTransaction trans,
                                                       Map<Long, ItemDTO> itemMap,
                                                       Map<String, String> unitNameMap,
                                                       Map<Long, WarehouseDTO> whMap,
                                                       Map<String, List<PoTransaction>> poMap) {
        PurchaseRequisitionReportDetail detail = new PurchaseRequisitionReportDetail();

        ItemDTO item = itemMap.get(trans.getItemId());
        detail.setItemCode(item != null ? item.getCode() : null);
        detail.setItemName(item != null ? item.getName() : trans.getItemName());

        WarehouseDTO wh = whMap.get(trans.getWarehouseId());
        detail.setWarehouseName(wh != null ? wh.getName() : null);

        detail.setUnit(unitNameMap.get(trans.getUnit()));

        detail.setQuantity(trans.getQuantity());
        detail.setUnitPrice(trans.getUnitCost() != null ? trans.getUnitCost() : BigDecimal.ZERO);
        detail.setAmount(trans.getTotalAmount() != null ? trans.getTotalAmount() : BigDecimal.ZERO);

        // PO tham chiếu: poMap đã group theo refCode = trans.getCode(), nên danh sách lấy được
        // đã chỉ đích danh PO transaction tham chiếu đúng dòng PR này
        List<PoTransaction> poTransList = poMap.getOrDefault(trans.getCode(), Collections.emptyList());
        String poCodes = poTransList.stream()
                .map(PoTransaction::getHeaderCode)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining(", "));
        detail.setReferenceCode(poCodes.isEmpty() ? null : poCodes);

        return detail;
    }

    private String mapLoaiYeuCau(String typeCode) {
        if (typeCode == null) return null;
        switch (typeCode) {
            case "PR":
                return "Mua hàng thường";
            case "PRR":
                return "Mua hàng trả lại";
            default:
                return typeCode;
        }
    }

    public String mapStatus(Integer status) {
        if (status == null) return null;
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
