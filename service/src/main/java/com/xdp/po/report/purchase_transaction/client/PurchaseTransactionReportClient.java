package com.xdp.po.report.purchase_transaction.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionMovement;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRequest;
import com.xdp.po.service.external.AbstractExternalApiClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Adapter nguồn của báo cáo mua hàng: xác định endpoint, bộ lọc và mapping danh mục theo batch.
 * Phần HTTP/envelope/lỗi nguồn kế thừa base liên service dùng chung của PO.
 */
@Component
public class PurchaseTransactionReportClient extends AbstractExternalApiClient {

    @Value("${nspace.service.scm-inv.URL:nothing}")
    private String inventoryUrl;

    @Value("${nspace.service.scm-inv.key:nothing}")
    private String inventoryKey;

    @Value("${nspace.service.md.URL:nothing}")
    private String masterDataUrl;

    @Value("${nspace.service.md.key:nothing}")
    private String masterDataKey;

    public PurchaseTransactionReportClient(RestClient restClient, ObjectMapper objectMapper, MessageSource messages) {
        super(restClient, objectMapper, messages);
    }

    /**
     * Chỉ gửi bộ lọc nguồn; số PO và nhà cung cấp được resolve trong service PO.
     */
    public List<PurchaseTransactionMovement> movements(
            RequestContext context,
            PurchaseTransactionReportRequest request
    ) {
        Map<String, Object> filter = Map.of(
                "fromDate", request.getFromDate(),
                "toDate", request.getToDate(),
                "transactions", request.getTransactions(),
                "itemCodes", request.getItemCodes(),
                "itemKeyword", request.getItemKeyword()
        );

        return fetch(
                context,
                "scm-inv-service",
                inventoryUrl,
                inventoryKey,
                "/report-support/purchase-transaction-movements",
                HttpMethod.POST,
                filter,
                new ParameterizedTypeReference<List<PurchaseTransactionMovement>>() {
                }
        );
    }

    /**
     * Endpoint MD hiện hữu trả danh mục theo company trong một lần gọi.
     */
    public Map<String, VendorDTO> vendors(RequestContext context, Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }

        List<VendorDTO> result = fetch(
                context,
                "MD-Service",
                masterDataUrl,
                masterDataKey,
                "/scm/vendor/list",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        return result.stream()
                .filter(vendor -> codes.contains(vendor.getCode()))
                .collect(Collectors.toMap(VendorDTO::getCode, Function.identity(), (first, second) -> first));
    }

    /**
     * Nạp tên đơn vị một lần theo company trước khi dựng các dòng UI.
     */
    public Map<String, String> unitNames(RequestContext context) {
        // Cùng endpoint/bộ lọc với SDK MD, nhưng đọc envelope trực tiếp để giữ lỗi gốc.
        // SDK UnitSharedService hiện chỉ giữ code rồi bọc lỗi "Error get org", làm mất message MD.
        List<UnitInfo> result = fetch(
                context,
                "MD-Service",
                masterDataUrl,
                masterDataKey,
                "/unit/list?type=all&status=1",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        return result.stream()
                .filter(unit -> unit.getCode() != null && unit.getName() != null)
                .collect(Collectors.toMap(UnitInfo::getCode, UnitInfo::getName, (first, second) -> first));
    }
}
