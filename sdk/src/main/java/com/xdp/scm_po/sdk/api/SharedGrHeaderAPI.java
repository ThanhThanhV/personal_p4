package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.GrHeaderDTO;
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

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public List<GrHeaderDTO> inventoryReferences(RequestContext context, String keyword, Long siteId, int page, int size) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL).path("/gr-header/inventory-refs")
                .queryParam("keyword", keyword == null ? "" : keyword)
                .queryParam("siteId", siteId == null ? -1L : siteId)
                .queryParam("page", page).queryParam("size", size).build().encode().toUriString();
        return exchangeList(uri, HttpMethod.GET, null, createHeader(context), new ParameterizedTypeReference<>() {}, false);
    }

    /** Kho goi ca khi thanh cong va khi loi; khong doi che do syncAuto. */
    public void updateInventorySync(RequestContext context, String code, boolean synced) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .pathSegment("gr-header", code, "inventory-sync")
                .queryParam("synced", synced)
                .build().encode().toUriString();
        exchange(uri, HttpMethod.PUT, null, createHeader(context));
    }

    public GrHeaderDTO getByCode(
            RequestContext context,
            String code
    ) {
        String uri = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .pathSegment(
                        "gr-header",
                        "get-by-code",
                        code
                )
                .toUriString();
        return exchange(
                uri,
                HttpMethod.GET,
                null,
                createHeader(context),
                new ParameterizedTypeReference<>() {
                },
                false
        );
    }

    public List<GrHeaderDTO> getByCodes(
            RequestContext context,
            Set<String> codes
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
                false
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
