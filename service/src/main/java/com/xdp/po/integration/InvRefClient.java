package com.xdp.po.integration;

import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.dto.GrInventoryProgressDTO;
import com.xdp.po.service.external.AbstractExternalApiClient;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpMethod;
import org.springframework.web.util.UriComponentsBuilder;
import com.xdp.lib.utils.MessageContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.*;

/**
 * Client goi scm-inv-service de tra cuu lien ket giua Phieu nhap kho (INV) va Hoa don (INVOICE_AP).
 */
@Slf4j
@Service
public class InvRefClient extends AbstractExternalApiClient {

    private final RestClient restClient;
    private final String invUrl;
    private final String key;

    public InvRefClient(
            RestClient.Builder restClientBuilder,
            @Value("${nspace.service.scm-inv.URL:${nspace.service.scm-inv.url:}}") String invUrl,
            @Value("${nspace.service.scm-inv.key:nothing}") String key,
            ObjectMapper mapper, MessageSource messages
    ) {
        super(restClientBuilder.build(), mapper, messages);
        this.invUrl = invUrl;
        this.key = key;
        this.restClient = restClientBuilder.build();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public Map<String, List<String>> findInvoicesByInvCodes(Long companyId, Set<String> invCodes) {
        if (invUrl == null || invUrl.isBlank() || invCodes == null || invCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        String url = invUrl + "/inv-ref-usage/invoices-by-inv-codes";
        try {
            BaseResponse<Map> resp = restClient.post()
                    .uri(url)
                    .header("cid", String.valueOf(companyId))
                    .header("uid", "system")
                    .header("key", key)
                    .body(invCodes)
                    .retrieve()
                    .body(new ParameterizedTypeReference<BaseResponse<Map>>() {
                    });
            if (resp != null && resp.isSuccess() && resp.getData() != null) {
                return (Map<String, List<String>>) resp.getData();
            }
        } catch (Exception e) {
            log.warn("[InvRefClient] Loi khi lay hoa don theo ma phieu nhap kho: {} - URL: {}", e.getMessage(), url);
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public Map<String, List<String>> findInvCodesByInvoices(Long companyId, Set<String> invoiceCodes) {
        if (invUrl == null || invUrl.isBlank() || invoiceCodes == null || invoiceCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        String url = invUrl + "/inv-ref-usage/inv-codes-by-invoices";
        try {
            BaseResponse<Map> resp = restClient.post()
                    .uri(url)
                    .header("cid", String.valueOf(companyId))
                    .header("uid", "system")
                    .header("key", key)
                    .body(invoiceCodes)
                    .retrieve()
                    .body(new ParameterizedTypeReference<BaseResponse<Map>>() {
                    });
            if (resp != null && resp.isSuccess() && resp.getData() != null) {
                return (Map<String, List<String>>) resp.getData();
            }
        } catch (Exception e) {
            log.warn("[InvRefClient] Loi khi lay ma phieu nhap kho theo hoa don: {} - URL: {}", e.getMessage(), url);
        }
        return Collections.emptyMap();
    }

    public Set<String> findInvCodeSetByInvoices(Long companyId, Set<String> invoiceCodes) {
        Map<String, List<String>> map = findInvCodesByInvoices(companyId, invoiceCodes);
        if (map == null || map.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> set = new HashSet<>();
        for (List<String> list : map.values()) {
            if (list != null) {
                set.addAll(list);
            }
        }
        return set;
    }

    public List<GrInventoryProgressDTO.Line> inventoryProgress(RequestContext context, String code) {
        return fetch(context, "Inventory", invUrl, key, path(code, "inventory-progress"), HttpMethod.GET, null,
                new ParameterizedTypeReference<List<GrInventoryProgressDTO.Line>>() {
                });
    }

    public Map<String, List<GrInventoryProgressDTO.Line>> approvedInventoryQuantities(
            RequestContext context, Set<String> codes) {
        if (codes.isEmpty()) {
            return Map.of();
        }
        // Chunk theo contract Kho, không gọi HTTP theo từng GR hoặc từng dòng hàng.
        List<String> allCodes = new ArrayList<>(codes);
        Map<String, List<GrInventoryProgressDTO.Line>> result = new HashMap<>();
        for (int start = 0; start < allCodes.size(); start += 200) {
            Set<String> batch = new LinkedHashSet<>(allCodes.subList(start, Math.min(start + 200, allCodes.size())));
            Map<String, List<GrInventoryProgressDTO.Line>> snapshot = fetch(context, "Inventory", invUrl, key,
                    "/gr-po/inventory-approved-quantities", HttpMethod.POST, batch,
                    new ParameterizedTypeReference<Map<String, List<GrInventoryProgressDTO.Line>>>() {
                    });
            // Không biến lỗi/thiếu kết quả thành lượng thực nhập bằng 0.
            if (!snapshot.keySet().equals(batch) || snapshot.values().stream().anyMatch(Objects::isNull)) {
                throw new BusinessException(
                        MessageContext.getMessage("common.validate.external_service.invalid_response"));
            }
            result.putAll(snapshot);
        }
        return result;
    }

    public List<GrInventoryProgressDTO.Attempt> inventoryAttempts(RequestContext context, String code) {
        return fetch(context, "Inventory", invUrl, key, path(code, "integration-attempts"), HttpMethod.GET, null,
                new ParameterizedTypeReference<List<GrInventoryProgressDTO.Attempt>>() {
                });
    }

    private String path(String code, String action) {
        return UriComponentsBuilder.fromPath("").pathSegment("gr-po", code, action).build().encode().toUriString();
    }

    /**
     * Trả về đúng các mã phiếu đã tồn tại ở Kho, dùng làm guard trước rollback GR.
     */
    public Set<String> findExistingInvCodes(Long companyId, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptySet();
        }
        if (invUrl == null || invUrl.isBlank()) {
            throw new IllegalStateException(MessageContext.getMessage("migration.inventory.config_missing"));
        }
        try {
            BaseResponse<Set<String>> resp = restClient.post().uri(invUrl + "/inv-header/codes/existing")
                    .header("cid", String.valueOf(companyId)).header("uid", "system").header("key", key)
                    .body(codes).retrieve().body(new ParameterizedTypeReference<BaseResponse<Set<String>>>() {
                    });
            if (resp == null || !resp.isSuccess() || resp.getData() == null) {
                throw new IllegalStateException(MessageContext.getMessage("migration.inventory.response_invalid"));
            }
            return new HashSet<>(resp.getData());
        } catch (Exception e) {
            throw new IllegalStateException(MessageContext.getMessage("migration.inventory.unavailable"), e);
        }
    }
}
