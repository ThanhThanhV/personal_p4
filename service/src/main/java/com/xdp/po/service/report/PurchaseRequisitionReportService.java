package com.xdp.po.service.report;

import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.OrgDTO;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.dto.scm.ItemDTO;
import com.xdp.md.sdk.shared.EmployeeSharedService;
import com.xdp.md.sdk.shared.ItemSharedService;
import com.xdp.md.sdk.shared.OrgSharedService;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.dto.PurTypeDTO;
import com.xdp.po.dto.response.PurchaseRequisitionReportResponse;
import com.xdp.po.dto.search.ReportSearch;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PoTransactionRepo;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.repository.PurTypeRepo;
import com.xdp.scm_inv.sdk.api.SharedWarehouseAPI;
import com.xdp.scm_inv.sdk.dto.WarehouseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchaseRequisitionReportService {
    private final PrHeaderRepo prHeaderRepository;
    private final PrTransactionRepo prTransactionRepository;
    private final PoTransactionRepo poTransactionRepository;
    private final PurTypeRepo purTypeRepository;
    private final EmployeeSharedService employeeClient;
    private final OrgSharedService orgClient;
    private final ItemSharedService itemClient;
    private final UnitSharedService unitSharedService;
    private final SharedWarehouseAPI warehouseClient;

    public List<PurchaseRequisitionReportResponse> getPRDetails(RequestContext context, ReportSearch search) {
        // 1. Lấy danh sách PR headers
        List<PrHeader> headers = prHeaderRepository.findByCompanyAndDateRange(
                context.getCompanyId(), search.getFromDate(), search.getToDate());
        if (headers.isEmpty()) {
            return Collections.emptyList();
        }

        // 2. Lấy tất cả transactions của các headers
        List<String> headerCodes = headers.stream()
                .map(PrHeader::getCode)
                .collect(Collectors.toList());

        List<PrTransaction> allTransactions = prTransactionRepository.findByHeaderCodeIn(headerCodes);

        Map<String, List<PrTransaction>> transactionsByHeader = allTransactions.stream()
                .collect(Collectors.groupingBy(PrTransaction::getHeaderCode));

        // 3. Gom các ID cần tra cứu
        Set<String> empIds = headers.stream()
                .map(PrHeader::getEmpId)
                .filter(Objects::nonNull)
                .map(String::valueOf)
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
        Map<String, Map<String, Object>> empMap =
                fetchEmployees(context.getCompanyId(), empIds);

        Map<Long, OrgDTO> orgMap =
                fetchOrgs(context.getCompanyId(), context.getRequester(), orgIds);

        Map<Long, ItemDTO> itemMap =
                fetchItems(context.getCompanyId(), itemIds);

        Map<String, String> unitNameMap =
                fetchUnits(context.getCompanyId());

        Map<Long, WarehouseDTO> whMap =
                fetchWarehouses(context, warehouseIds);

        Map<String, PurTypeDTO> typeMap =
                fetchPurTypes(context.getCompanyId(), prTypes);

        Map<String, List<PoTransaction>> poMap =
                fetchPoTransactions(context.getCompanyId(), prTransactionCodes);

        // 5. Map sang DTO
        List<PurchaseRequisitionReportResponse> result = new ArrayList<>();

        for (PrHeader header : headers) {
            List<PrTransaction> transactions =
                    transactionsByHeader.getOrDefault(header.getCode(), Collections.emptyList());

            for (PrTransaction trans : transactions) {
                PurchaseRequisitionReportResponse dto = mapToDTO(
                        header,
                        trans,
                        empMap,
                        orgMap,
                        itemMap,
                        unitNameMap,
                        whMap,
                        typeMap,
                        poMap
                );
                result.add(dto);
            }
        }

        return result;
    }

    public Map<String, Map<String, Object>> fetchEmployees(Long companyId, Set<String> empIds) {
        Map<String, Map<String, Object>> result = new HashMap<>();
        for (String empId : empIds) {
            try {
                Map<String, Object> emp = employeeClient.getEmployeeInfo(companyId, empId);
                if (emp != null) {
                    result.put(empId, emp);
                }
            } catch (Exception e) {
                log.warn("Không thể lấy thông tin employee với ID: {}", empId, e);
            }
        }
        return result;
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

    public Map<Long, ItemDTO> fetchItems(Long companyId, Set<Long> itemIds) {
        if (itemIds.isEmpty()) return Collections.emptyMap();
        try {
            List<ItemDTO> allItems = itemClient.getListSCMItemByCompanyId(companyId, null, 1);
            return allItems.stream()
                    .filter(item -> itemIds.contains(item.getId()))
                    .collect(Collectors.toMap(ItemDTO::getId, Function.identity()));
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

    public Map<Long, WarehouseDTO> fetchWarehouses(RequestContext context, Set<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyMap();
        try {
            List<WarehouseDTO> list = warehouseClient.getByIds(context, ids);
            return list.stream().collect(Collectors.toMap(WarehouseDTO::getId, Function.identity()));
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

    public PurchaseRequisitionReportResponse mapToDTO(PrHeader header, PrTransaction trans,
                                                      Map<String, Map<String, Object>> empMap,
                                                      Map<Long, OrgDTO> orgMap,
                                                      Map<Long, ItemDTO> itemMap,
                                                      Map<String, String> unitNameMap,
                                                      Map<Long, WarehouseDTO> whMap,
                                                      Map<String, PurTypeDTO> typeMap,
                                                      Map<String, List<PoTransaction>> poMap) {
        PurchaseRequisitionReportResponse dto = new PurchaseRequisitionReportResponse();

        dto.setRequestDate(header.getRequestDate());

        Map<String, Object> emp = empMap.get(String.valueOf(header.getEmpId()));
        dto.setRequester(emp != null ? (String) emp.get("full_name") : null);

        OrgDTO org = orgMap.get(header.getOrgId());
        dto.setRequestOrg(org != null ? org.getName() : null);

        dto.setRequestCode(header.getCode());

        PurTypeDTO purType = typeMap.get(header.getType());
        dto.setRequestType(purType != null ? purType.getName() : mapLoaiYeuCau(header.getType()));

        ItemDTO item = itemMap.get(trans.getItemId());
        dto.setItemCode(item != null ? item.getCode() : trans.getItemCode());
        dto.setItemName(item != null ? item.getName() : trans.getItemName());

        WarehouseDTO wh = whMap.get(trans.getWarehouseId());
        dto.setWarehouseName(wh != null ? wh.getName() : null);

        dto.setUnit(unitNameMap.get(trans.getUnit()));

        dto.setQuantity(BigDecimal.valueOf(trans.getQuantity()));
        dto.setUnitPrice(trans.getUnitCost() != null ? BigDecimal.valueOf(trans.getUnitCost()) : BigDecimal.ZERO);
        dto.setAmount(trans.getTotalAmount() != null ? trans.getTotalAmount() : BigDecimal.ZERO);

        // PO tham chiếu
        List<PoTransaction> poTransList = poMap.getOrDefault(trans.getCode(), Collections.emptyList());
        String poCodes = poTransList.stream()
                .filter(po -> header.getCode().equals(po.getRefHeaderCode()))
                .map(PoTransaction::getHeaderCode)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining(", "));
        dto.setReferenceCode(poCodes.isEmpty() ? null : poCodes);

        dto.setStatus(mapStatus(header.getStatus()));

        return dto;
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

    private String mapStatus(Integer status) {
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