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

        // FR-004: Incoterm + Delivery Point
        // TODO: Xác nhận path thực tế với MDM team trước khi deploy
        INCOTERM_VERSIONS("MD_INCOTERM_VERSIONS", "/md-api/dictionary/incoterm/versions"),
        INCOTERM_TERMS(   "MD_INCOTERM_TERMS",    "/md-api/dictionary/incoterm/terms"),
        DELIVERY_POINTS(  "MD_DELIVERY_POINTS",   "/md-api/dictionary/loan/delivery-point");

        private final String key;
        private final String path;

        MdContextPath(String key, String path) {
            this.key = key;
            this.path = path;
        }

    }

    // =========================================================
    // FR-004: Incoterm + Delivery Point (placeholder — paths
    // cần xác nhận với MDM team; trả List.of() nếu MDM chưa sẵn)
    // =========================================================

    /**
     * Danh sách Incoterm version (level 0, parentId=null) — cho FE dropdown chọn phiên bản.
     * Cache key: companyId:MD_INCOTERM_VERSIONS:all
     * TODO: Xác nhận path "/md-api/dictionary/incoterm/versions" với MDM team.
     */
    public List<Map<String, Object>> getIncotermVersions(RequestContext context) {
        MdContextPath api = MdContextPath.INCOTERM_VERSIONS;
        String cacheKey = "all";

        List<Map<String, Object>> cached = getFromCache(context, api.getKey(), cacheKey);
        if (cached != null) return cached;

        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path(api.getPath())
                .queryParam("status", 1)
                .build().toUriString();

        List<Map<String, Object>> result = fetch(context, url, HttpMethod.GET, null,
                new ParameterizedTypeReference<>() {});

        if (ObjectUtils.isNotEmpty(result)) {
            putToCache(context, api.getKey(), cacheKey, result);
        }

        return result != null ? result : List.of();
    }

    /**
     * Danh sách Incoterm term theo version (cascade dropdown).
     * versionId là Long Snowflake ID của version đã chọn.
     * Cache key: companyId:MD_INCOTERM_TERMS:{versionId}
     * TODO: Xác nhận query param: "parentId" hay "versionId" — hỏi MDM team.
     */
    public List<Map<String, Object>> getIncotermTermsByVersion(RequestContext context, Long versionId) {
        if (versionId == null) return List.of();
        MdContextPath api = MdContextPath.INCOTERM_TERMS;
        String cacheKey = String.valueOf(versionId);

        List<Map<String, Object>> cached = getFromCache(context, api.getKey(), cacheKey);
        if (cached != null) return cached;

        String url = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path(api.getPath())
                .queryParam("parentId", versionId)   // TODO: confirm param name với MDM
                .queryParam("status", 1)
                .build().toUriString();

        List<Map<String, Object>> result = fetch(context, url, HttpMethod.GET, null,
                new ParameterizedTypeReference<>() {});

        if (ObjectUtils.isNotEmpty(result)) {
            putToCache(context, api.getKey(), cacheKey, result);
        }

        return result != null ? result : List.of();
    }

    /**
     * Danh sách điểm giao nhận (Điểm xuất / Điểm đến) — paginated.
     * Trả raw Map để FE tự bind; id trong response là Long Snowflake.
     * TODO: Xác nhận delivery-point id type (Long vs String) trước khi dùng.
     */
    public Map<String, Object> getDeliveryPoints(RequestContext context, String keyword,
                                                  int page, int size) {
        MdContextPath api = MdContextPath.DELIVERY_POINTS;

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(serviceBaseUrl())
                .path(api.getPath())
                .queryParam("status", 1)
                .queryParam("page", page)
                .queryParam("size", size);

        if (ObjectUtils.isNotEmpty(keyword)) {
            builder.queryParam("keyword", keyword);
        }

        Map<String, Object> result = fetch(context, builder.build().toUriString(),
                HttpMethod.GET, null, new ParameterizedTypeReference<>() {});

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