package com.xdp.po.report.purchase_transaction.client;

import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BaseState;
import com.xdp.md.sdk.dto.scm.VendorDTO;
import com.xdp.md.sdk.dto.UnitInfo;
import com.xdp.md.sdk.shared.UnitSharedService;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionMovement;
import com.xdp.po.report.purchase_transaction.dto.PurchaseTransactionReportRequest;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.function.Function;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Đọc nguồn Kho và danh mục MD theo batch; lỗi nguồn phải báo rõ, không đổi thành báo cáo rỗng.
 */
@Component
@RequiredArgsConstructor
public class PurchaseTransactionReportClient {

    private final RestClient restClient;
    private final UnitSharedService units;

    @Value("${nspace.service.scm-inv.URL:nothing}")
    private String inventoryUrl;

    @Value("${nspace.service.scm-inv.key:nothing}")
    private String inventoryKey;

    @Value("${nspace.service.md.URL:nothing}")
    private String masterDataUrl;

    @Value("${nspace.service.md.key:nothing}")
    private String masterDataKey;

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
                inventoryUrl,
                inventoryKey,
                "/report-support/purchase-transaction-movements",
                HttpMethod.POST,
                filter,
                new ParameterizedTypeReference<BaseResponse<List<PurchaseTransactionMovement>>>() {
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
    public Map<String, String> unitNames(Long companyId) {
        try {
            List<UnitInfo> result = units.getAllUnitInfoByCompany(companyId, null, 1);
            if (result == null) {
                throw new BusinessException(ValidationCode.report_purchase_transaction_source_unavailable);
            }

            return result.stream()
                    .filter(unit -> unit.getCode() != null && unit.getName() != null)
                    .collect(Collectors.toMap(UnitInfo::getCode, UnitInfo::getName, (first, second) -> first));
        } catch (RuntimeException exception) {
            throw unavailable(exception);
        }
    }

    private <T> T fetch(
            RequestContext context,
            String baseUrl,
            String key,
            String path,
            HttpMethod method,
            Object body,
            ParameterizedTypeReference<BaseResponse<T>> responseType
    ) {
        try {
            RestClient.RequestBodySpec call = restClient.method(method)
                    .uri(UriComponentsBuilder.fromUriString(baseUrl).path(path).build().toUriString())
                    .header("cid", context.getCompanyId().toString())
                    .header("uid", context.getRequester() == null ? "system" : context.getRequester())
                    .header("Accept-Language", LocaleContextHolder.getLocale().toLanguageTag())
                    .header("key", key);

            if (body != null) {
                call.body(body);
            }

            BaseResponse<T> response = call.retrieve().body(responseType);
            if (response == null
                    || !BaseState.ResponseCode.SUCCESS.getCode().equals(response.getCode())
                    || response.getData() == null) {
                throw new BusinessException(ValidationCode.report_purchase_transaction_source_unavailable);
            }

            return response.getData();
        } catch (BusinessException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw unavailable(exception);
        }
    }

    private BusinessException unavailable(RuntimeException cause) {
        BusinessException failure = new BusinessException(ValidationCode.report_purchase_transaction_source_unavailable);
        failure.initCause(cause);

        return failure;
    }
}
