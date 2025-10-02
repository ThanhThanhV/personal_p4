package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import com.xdp.scm_po.sdk.dto.request.PoRequest;
import com.xdp.scm_po.sdk.dto.response.PoResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@Service
public class SharedPoTransactionAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedPoTransactionAPI(RestTemplateBuilder builder) {
        super(builder);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public List<PoTransactionDTO> getByPoHeaderId(Long cid, String uid, Long poHeaderId) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .pathSegment("purchasing/po/item", "header", String.valueOf(poHeaderId))
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<PoTransactionDTO> getByPoHeaderCode(Long cid, String uid, String poHeaderCode) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .pathSegment("purchasing/po/item", "header", String.valueOf(poHeaderCode))
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public PoResponse getListBy(Long cid, String uid, PoRequest request) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/purchasing/po/item/header/list-by")
                .toUriString();

        return exchange(URI, HttpMethod.POST, request, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

}
