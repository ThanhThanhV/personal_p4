package com.xdp.po.service.external;

import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.external.SoTransactionRefPODTO;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * TASK-007946 — gọi sang so-service-v3 (REST thuần, KHÔNG qua SDK — service này không publish
 * module sdk riêng) cho field "Đơn bán hàng" ở popup PO. Thay thế hoàn toàn
 * SharedSoTransactionAPI/SharedRefUsageSoAPI (scm-so-sdk cũ, trỏ scm-so-service) theo yêu cầu lead
 * — Task 6 gốc chuyển hẳn sang so-service-v3 (xem SoTransactionApi.java bên so-service-v3).
 */
@Slf4j
@Service
public class ExecuteSoV3Service extends AbstractExternalService {

    @Value("${nspace.service.so-v3.URL:nothing}")
    private String baseUrl;

    @Value("${nspace.service.so-v3.key:nothing}")
    private String serviceKey;

    public ExecuteSoV3Service(RedissonClient redissonClient) {
        super(redissonClient);
    }

    @Override
    protected String serviceName() {
        return "SO-SERVICE-V3";
    }

    @Override
    protected String serviceBaseUrl() {
        return baseUrl;
    }

    @Override
    protected HttpHeaders buildHeaders(RequestContext context) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("cid", String.valueOf(context.getCompanyId()));
        headers.set("uid", context.getRequester());
        headers.set("key", serviceKey);
        return headers;
    }

    /** Dòng SO theo item, chỉ đơn đã duyệt, kèm remainingQuantity (đã trừ ledger). KHÔNG phân trang. */
    public List<SoTransactionRefPODTO> searchForRefPO(RequestContext context, Long itemId) {
        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path("/so-transaction/search-for-po")
                .build().toUriString();

        List<SoTransactionRefPODTO> result = fetch(context, url, HttpMethod.POST,
                Map.of("itemId", itemId),
                new ParameterizedTypeReference<>() {});

        return result != null ? result : List.of();
    }

    /** Cộng dồn SL dòng SO đã bị 1 dòng PO chiếm. */
    public void saveUsage(RequestContext context, Long soTransactionId, Long poTransactionId, BigDecimal quantity) {
        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path("/so-transaction/usage/save")
                .build().toUriString();

        fetch(context, url, HttpMethod.POST,
                Map.of("soTransactionId", soTransactionId, "poTransactionId", poTransactionId, "quantity", quantity),
                new ParameterizedTypeReference<>() {});
    }

    /** Trừ lại SL đã cộng ở saveUsage — row ledger KHÔNG bị xoá. */
    public void cancelUsage(RequestContext context, Long soTransactionId, Long poTransactionId, BigDecimal quantity) {
        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path("/so-transaction/usage/cancel")
                .build().toUriString();

        fetch(context, url, HttpMethod.POST,
                Map.of("soTransactionId", soTransactionId, "poTransactionId", poTransactionId, "quantity", quantity),
                new ParameterizedTypeReference<>() {});
    }
}
