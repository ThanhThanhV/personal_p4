package com.xdp.po.integration;

import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.HttpUtils;
import com.xdp.po.utils.ApplicationConstants;
import io.vertx.core.json.JsonObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Danh sách Đơn bán hàng (SO) đã duyệt cho ô chọn "Đơn bán hàng" trên màn Đơn mua hàng (PO).
 * Đi S2S bằng key vì nhân viên mua hàng không cần quyền xem bên scm-so.
 */
@Slf4j
@Service
public class SalesOrderLookupClient {

    @Value("${nspace.service.scm-so.URL:${nspace.service.scm-so.url:}}")
    private String scmSoUrl;

    @Value("${nspace.service.scm-so.key:nothing}")
    private String key;

    private HttpHeaders headers(RequestContext ctx) {
        HttpHeaders h = new HttpHeaders();
        h.set("uid", ctx.getRequester());
        h.set("cid", String.valueOf(ctx.getCompanyId()));
        h.set("key", key);
        return h;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public Map<String, Object> approvedSalesOrders(RequestContext ctx, String keyword, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        if (scmSoUrl == null || scmSoUrl.isBlank()) {
            return pageOf(List.of(), safePage, safeSize, 0, false);
        }
        String kw = keyword == null || keyword.isBlank() ? "#" : keyword.trim();
        String url = scmSoUrl + "/so-header/list";
        JsonObject payload = new JsonObject()
                .put("keyword", kw)
                .put("status", ApplicationConstants.STATUS_APPROVED);
        try {
            HttpEntity<?> req = HttpUtils.createRequestEntity(HttpMethod.POST, headers(ctx), payload);
            BaseResponse<List> resp = HttpUtils.internalRequest(url, HttpMethod.POST, req, List.class);
            if (resp == null || !resp.isSuccess() || resp.getData() == null) {
                log.warn("scm-so-service tra loi khi lay don ban hang da duyet: {}",
                        resp != null ? resp.getMessage() : "null response");
                return pageOf(List.of(), safePage, safeSize, 0, false);
            }
            List<Map<String, Object>> all = ((List<Map<String, Object>>) resp.getData()).stream()
                    .filter(item -> item != null && item.get("id") != null && item.get("code") != null)
                    .map(item -> Map.<String, Object>of(
                            "id", item.get("id"),
                            "code", item.get("code"),
                            "name", Objects.toString(item.get("name"), "")))
                    .toList();

            int total = all.size();
            int from = Math.min(safePage * safeSize, total);
            int to = Math.min(from + safeSize, total);
            return pageOf(all.subList(from, to), safePage, safeSize, total, to < total);
        } catch (Exception e) {
            log.warn("Lay danh sach don ban hang da duyet loi: {} — URL {}", e.getMessage(), url);
            return pageOf(List.of(), safePage, safeSize, 0, false);
        }
    }

    private Map<String, Object> pageOf(List<Map<String, Object>> content, int page, int size, int total, boolean hasMore) {
        return Map.of("content", content, "page", page, "size", size, "totalElements", total, "hasMore", hasMore);
    }
}
