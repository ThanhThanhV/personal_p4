package com.xdp.po.integration;

import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.HttpUtils;
import io.vertx.core.json.JsonObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Danh sách HỢP ĐỒNG MUA cho ô chọn "Số hợp đồng" trên màn đơn mua.
 *
 * <p>Đi S2S bằng key chứ KHÔNG để giao diện gọi thẳng contract-service: endpoint bên đó có
 * {@code @ActionMapping(VIEW)} nên đòi người dùng có quyền xem hợp đồng, mà nhân viên mua hàng
 * thường không được cấp quyền eContract — gọi thẳng sẽ ra 403 và ô chọn rỗng không lý do.
 *
 * <p>Lọc {@code type=purchase_contract}: đơn mua chỉ được neo hợp đồng mua. Trước đây ô này là ô
 * nhập tay nên gõ nhầm số hợp đồng bán vào cũng không ai chặn.
 *
 * <p>Lỗi ⇒ trả rỗng: ô chọn trống còn đỡ hơn chặn cả màn tạo đơn mua.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContractLookupClient {

    private static final String PURCHASE_CONTRACT = "purchase_contract";

    @Value("${nspace.service.contract.url:}")
    private String contractUrl;

    @Value("${nspace.service.contract.key:nothing}")
    private String key;

    @jakarta.annotation.PostConstruct
    void warnIfUnconfigured() {
        if (contractUrl == null || contractUrl.isBlank()) {
            log.error("THIEU CAU HINH nspace.service.contract.url — o chon So hop dong tren don mua se RONG. "
                    + "Cum dev/beta doc ConfigMap, sua yml trong repo KHONG tu sang.");
        }
    }

    private HttpHeaders headers(RequestContext ctx) {
        HttpHeaders h = new HttpHeaders();
        h.set("uid", ctx.getRequester());
        h.set("cid", String.valueOf(ctx.getCompanyId()));
        h.set("key", key);
        return h;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public List<Map<String, Object>> purchaseContracts(RequestContext ctx, String keyword) {
        if (contractUrl == null || contractUrl.isBlank()) {
            return List.of();
        }
        String kw = keyword == null || keyword.isBlank() ? "#" : keyword.trim();
        String url = contractUrl + "/contract/approved-list?type=" + PURCHASE_CONTRACT
                + "&level=ALL&keyword=" + URLEncoder.encode(kw, StandardCharsets.UTF_8);
        try {
            HttpEntity<?> req = HttpUtils.createRequestEntity(HttpMethod.GET, headers(ctx), new JsonObject());
            BaseResponse<List> resp = HttpUtils.internalRequest(url, HttpMethod.GET, req, List.class);
            if (!resp.isSuccess() || resp.getData() == null) {
                log.warn("contract-service tra loi khi lay hop dong mua: {}", resp.getMessage());
                return List.of();
            }
            return (List<Map<String, Object>>) resp.getData();
        } catch (Exception e) {
            log.warn("Lay danh sach hop dong mua loi: {} — URL {}", e.getMessage(), url);
            return List.of();
        }
    }
}
