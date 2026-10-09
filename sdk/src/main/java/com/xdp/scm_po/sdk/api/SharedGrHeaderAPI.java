package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.PageResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.GrHeaderDTO;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Set;

@Service
public class SharedGrHeaderAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedGrHeaderAPI(RestClient restClient) {
        super(restClient);
    }

    /** Query native tai PO, tra trang da loc kha dung; khong nuot loi API. */
    public PageResponse<GrHeaderDTO> inventoryReferencePage(
            RequestContext context,
            GrInvRefSearch request,
            int page,
            int size
    ) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/gr-inv-ref/refs")
                .queryParam("page", page).queryParam("size", size)
                .build().encode().toUriString();
        return exchangePage(uri, HttpMethod.POST, request, createHeader(context),
                new ParameterizedTypeReference<>() {
                });
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    /** Doc GR da duyet cho kho; loi API phai tra len caller, khong gia lam het du lieu. */
    public List<GrHeaderDTO> inventoryReferences(
            RequestContext context,
            String keyword,
            Long siteId,
            int page,
            int size
    ) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/gr-header/inventory-refs")
                .queryParam("keyword", keyword == null ? "" : keyword)
                .queryParam("siteId", siteId == null ? -1L : siteId)
                .queryParam("page", page)
                .queryParam("size", size)
                .build().encode().toUriString();
        return exchangeList(uri, HttpMethod.GET, null, createHeader(context),
                new ParameterizedTypeReference<>() {
                }, true);
    }

    /** Kho goi ca khi thanh cong va khi loi; khong doi che do syncAuto. */
    public void updateInventorySync(RequestContext context, String code, boolean synced) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .pathSegment("gr-header", code, "inventory-sync")
                .queryParam("synced", synced)
                .build().encode().toUriString();
        exchange(uri, HttpMethod.PUT, null, createHeader(context));
    }

    public GrHeaderDTO getByCode(RequestContext context, String code) {
        return getByCode(context, code, false);
    }

    /** Caller tham chieu dung strict=true de loi PO khong bi hieu la GR khong ton tai. */
    public GrHeaderDTO getByCode(RequestContext context, String code, boolean strict) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .pathSegment("gr-header", "get-by-code", code)
                .build().encode().toUriString();
        return exchange(uri, HttpMethod.GET, null, createHeader(context),
                new ParameterizedTypeReference<>() {
                }, strict);
    }

    public List<GrHeaderDTO> getByCodes(RequestContext context, Set<String> codes) {
        return getByCodes(context, codes, false);
    }

    /** Validate tham chieu dung strict=true de khong bien loi PO thanh danh sach rong. */
    public List<GrHeaderDTO> getByCodes(
            RequestContext context,
            Set<String> codes,
            boolean strict
    ) {
        String uri = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/gr-header/get-by-codes")
                .toUriString();

        return exchangeList(
                uri,
                HttpMethod.POST,
                codes,
                createHeader(context),
                new ParameterizedTypeReference<>() {
                },
                strict
        );
    }

    public void closeDataGRWithInvoiceAP(
            RequestContext context,
            Set<String> grHeaderCodes
    ) {
        String uri = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/gr-header/close-data/gr-with-invoice-ap")
                .toUriString();

        exchange(uri, HttpMethod.PUT, grHeaderCodes, createHeader(context));
    }

    public void cancelDataWithInvAndFM(
            RequestContext context,
            Set<String> codes
    ) {
        String uri = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/gr-header/cancel-data/inv-and-fm")
                .toUriString();

        exchange(uri, HttpMethod.PUT, codes, createHeader(context));
    }

}
