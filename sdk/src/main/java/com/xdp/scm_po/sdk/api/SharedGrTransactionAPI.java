package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.PageResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.GrInvLineDTO;
import com.xdp.scm_po.sdk.dto.GrInvRefSearch;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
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
public class SharedGrTransactionAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedGrTransactionAPI(RestClient restClient) {
        super(restClient);
    }

    /** Query native tai PO, tra trang da loc kha dung; khong nuot loi API. */
    public PageResponse<GrInvLineDTO> inventoryLinePage(
            RequestContext context,
            GrInvRefSearch request,
            int page,
            int size
    ) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/gr-inv-ref/lines")
                .queryParam("page", page).queryParam("size", size)
                .build().encode().toUriString();
        return exchangePage(uri, HttpMethod.POST, request, createHeader(context),
                new ParameterizedTypeReference<>() {
                });
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    /** Khong bo qua loi nguon/usage vi luong kha dung phai dua tren du lieu PO day du. */
    public List<GrTransactionDTO> inventoryLines(RequestContext context, Set<String> codes) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/gr-transaction/inventory-lines")
                .toUriString();
        return exchangeList(uri, HttpMethod.POST, codes, createHeader(context),
                new ParameterizedTypeReference<>() {
                }, true);
    }

    public List<GrTransactionDTO> getByHeaderId(RequestContext context, Long headerId) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .pathSegment("gr-transaction", "header", String.valueOf(headerId))
                .toUriString();

        return exchangeList(URI, HttpMethod.GET, null, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<GrTransactionDTO> getByHeaderCode(RequestContext context, String headerCode) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .pathSegment("gr-transaction", "header-code", headerCode)
                .toUriString();

        return exchangeList(URI, HttpMethod.GET, null, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public GrTransactionDTO getByCode(RequestContext context, String code) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .pathSegment("gr-transaction", "get-by-code", code)
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<GrTransactionDTO> getByCodes(RequestContext context, Set<String> codes) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/gr-transaction/get-by-codes")
                .toUriString();

        return exchangeList(URI, HttpMethod.POST, codes, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<GrTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/gr-transaction/get-by-ids")
                .toUriString();

        return exchangeList(URI, HttpMethod.POST, ids, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }


    public List<GrTransactionDTO> getByPoTransactionIds(RequestContext context, Set<Long> poTransactionIds) {
        String URI = org.springframework.web.util.UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/gr-transaction/by-po-transaction-ids")
                .toUriString();

        return exchangeList(URI, org.springframework.http.HttpMethod.POST, poTransactionIds, createHeader(context), new org.springframework.core.ParameterizedTypeReference<>() {
                }, false
        );
    }

}
