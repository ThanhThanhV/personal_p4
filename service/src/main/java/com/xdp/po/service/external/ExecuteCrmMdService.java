package com.xdp.po.service.external;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_inv.sdk.dto.crm.VendorDTO;
import com.xdp.scm_inv.sdk.dto.erp.TermDTO;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.*;

@Slf4j
@Service
public class ExecuteCrmMdService extends AbstractExternalService {

    @Value("${nspace.service.md.URL:nothing}")
    private String baseUrl;

    @Value("${nspace.service.md.key:nothing}")
    private String serviceKey;

    public ExecuteCrmMdService(RedissonClient redissonClient) {
        super(redissonClient);
    }

    @Override
    protected String serviceName() {
        return "MD-CRM-SERVICE";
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

    @Getter
    public enum MdContextPath {
        VENDOR("CRM_VENDOR", "/scm/vendor/list"),

        // FR-004: Incoterm + Delivery Point — paths xác nhận từ md-service-v3 source
        INCOTERM_VERSIONS("MD_INCOTERM_VERSIONS", "/crm/incoterm-versions/get-all"),
        INCOTERM_TERMS(   "MD_INCOTERM_TERMS",    "/crm/incoterms/list/search"),
        DELIVERY_POINTS(  "MD_DELIVERY_POINTS",   "/crm/delivery-points/list/search");

        private final String key;
        private final String path;

        MdContextPath(String key, String path) {
            this.key = key;
            this.path = path;
        }
    }

    // =========================================================
    // FR-004: Incoterm + Delivery Point
    // Paths xác nhận từ md-service-v3:
    //   GET  /crm/incoterm-versions/get-all?companyId=
    //   POST /crm/incoterms/list/search   (body: IncotermSearchRequestDTO)
    //   POST /crm/delivery-points/list/search (body: DeliveryPointSearchRequestDTO)
    // =========================================================

    /**
     * Danh sách tất cả Incoterm version của tenant — cho FE dropdown chọn phiên bản.
     * MD endpoint: GET /crm/incoterm-versions/get-all?companyId={cid}
     * Cache TTL: 10 phút (config trong AbstractExternalService).
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getIncotermVersions(RequestContext context) {
        MdContextPath api = MdContextPath.INCOTERM_VERSIONS;
        String cacheKey = "all";

        List<Map<String, Object>> cached = getFromCache(context, api.getKey(), cacheKey);
        if (cached != null) return cached;

        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path(api.getPath())
                .queryParam("companyId", context.getCompanyId())
                .build().toUriString();

        List<Map<String, Object>> result = fetch(context, url, HttpMethod.GET, null,
                new ParameterizedTypeReference<>() {});

        if (ObjectUtils.isNotEmpty(result)) {
            putToCache(context, api.getKey(), cacheKey, result);
        }

        return result != null ? result : List.of();
    }

    /**
     * Danh sách Incoterm term theo version — cascade dropdown.
     * MD endpoint: POST /crm/incoterms/list/search (body: {companyId, incotermVersionId, status:1})
     * Response là Page — lấy field "content".
     * Cache key: companyId:MD_INCOTERM_TERMS:{versionId}
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getIncotermTermsByVersion(RequestContext context, Long versionId) {
        if (versionId == null) return List.of();
        MdContextPath api = MdContextPath.INCOTERM_TERMS;
        String cacheKey = String.valueOf(versionId);

        List<Map<String, Object>> cached = getFromCache(context, api.getKey(), cacheKey);
        if (cached != null) return cached;

        // POST body: IncotermSearchRequestDTO
        Map<String, Object> body = Map.of(
                "companyId",          context.getCompanyId(),
                "incotermVersionId",  versionId,
                "status",             1
        );

        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path(api.getPath())
                .queryParam("page", 0)
                .queryParam("size", 200)   // load đủ cho 1 phiên bản (Incoterms® <= 11 terms)
                .build().toUriString();

        // MD trả Page<IncotermDTO> → data là Map {content:[...], totalElements:N, ...}
        Map<String, Object> page = fetch(context, url, HttpMethod.POST, body,
                new ParameterizedTypeReference<>() {});

        List<Map<String, Object>> result = page != null
                ? (List<Map<String, Object>>) page.get("content")
                : null;

        if (ObjectUtils.isNotEmpty(result)) {
            putToCache(context, api.getKey(), cacheKey, result);
        }

        return result != null ? result : List.of();
    }

    /**
     * Tìm kiếm điểm giao nhận phân trang — cho FE autocomplete Điểm xuất/Điểm đến.
     * MD endpoint: POST /crm/delivery-points/list/search (body: DeliveryPointSearchRequestDTO)
     * Trả nguyên Page Map để FE tự bind pagination.
     */
    public Map<String, Object> getDeliveryPoints(RequestContext context, String keyword,
                                                  int page, int size) {
        MdContextPath api = MdContextPath.DELIVERY_POINTS;

        Map<String, Object> body = new java.util.HashMap<>();
        body.put("companyId", context.getCompanyId());
        body.put("status",    1);
        if (ObjectUtils.isNotEmpty(keyword)) {
            body.put("keyword", keyword);
        }

        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path(api.getPath())
                .queryParam("page", page)
                .queryParam("size", size)
                .build().toUriString();

        Map<String, Object> result = fetch(context, url, HttpMethod.POST, body,
                new ParameterizedTypeReference<>() {});

        return result != null ? result : Map.of();
    }

    public Map<String, VendorDTO> getVendorByMap(RequestContext context, Set<String> codes) {
        MdContextPath api = MdContextPath.VENDOR;

        Map<String, VendorDTO> result = new HashMap<>();
        List<String> missingCodes = new ArrayList<>();

        for (String code : codes) {
            VendorDTO cached = getFromCache(context, api.getKey(), code);

            if (cached != null) {
                result.put(code, cached);
            } else {
                missingCodes.add(code);
            }
        }

        if (ObjectUtils.isNotEmpty(missingCodes)) {
            String url = UriComponentsBuilder
                    .fromUriString(serviceBaseUrl())
                    .path(api.getPath())
                    .build()
                    .toUriString();

            List<VendorDTO> fetched = fetch(context, url, HttpMethod.GET, null,
                    new ParameterizedTypeReference<>() {
                    }
            );

            if (ObjectUtils.isNotEmpty(fetched)) {
                fetched.forEach(data -> {
                    String key = data.getCode();
                    putToCache(context, api.getKey(), key, data);
                    result.put(key, data);
                });
            }
        }

        return result;
    }

}