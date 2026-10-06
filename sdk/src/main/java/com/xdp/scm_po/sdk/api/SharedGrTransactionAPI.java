package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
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

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public List<GrTransactionDTO> inventoryLines(RequestContext context, Set<String> codes) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL).path("/gr-transaction/inventory-lines").toUriString();
        return exchangeList(uri, HttpMethod.POST, codes, createHeader(context), new ParameterizedTypeReference<>() {}, false);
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

}
