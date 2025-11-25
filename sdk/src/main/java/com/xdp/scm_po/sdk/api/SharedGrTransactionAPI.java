package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import com.xdp.scm_po.sdk.dto.request.GrRequest;
import com.xdp.scm_po.sdk.dto.response.GrResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SharedGrTransactionAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedGrTransactionAPI(RestTemplateBuilder builder) {
        super(builder);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public List<GrTransactionDTO> getByHeaderId(Long cid, String uid, Long headerId) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .pathSegment("gr-transaction", "header", String.valueOf(headerId))
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<GrTransactionDTO> getByHeaderCode(Long cid, String uid, String headerCode) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .pathSegment("gr-transaction", "header", headerCode)
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public GrTransactionDTO getByCode(Long cid, String uid, String code) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .pathSegment("gr-transaction", "get-by-code", code)
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<GrTransactionDTO> getByCodes(Long cid, String uid, Set<String> codes) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/gr-transaction/get-by-codes")
                .toUriString();

        return exchange(URI, HttpMethod.POST, codes, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<GrTransactionDTO> getByIds(Long cid, String uid, Set<Long> ids) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/gr-transaction/get-by-ids")
                .toUriString();

        return exchange(URI, HttpMethod.POST, ids, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    /*public GrResponse getListBy(Long cid, String uid, GrRequest request) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/gr-transaction/header/list-by")
                .toUriString();

        return exchange(URI, HttpMethod.POST, request, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }*/

    /*public void updateQuantityInv(Long cid, String uid, Map<String, Double> updateByMap) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/gr-transaction/update-quantity-inv")
                .toUriString();

        exchange(URI, HttpMethod.PUT, updateByMap, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }*/

}
