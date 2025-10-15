package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.GrnHeaderDTO;
import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
import com.xdp.scm_po.sdk.dto.request.GrnRequest;
import com.xdp.scm_po.sdk.dto.response.GrnResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Set;

@Service
public class SharedGrnHeaderAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedGrnHeaderAPI(RestTemplateBuilder builder) {
        super(builder);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public GrnHeaderDTO getByCode(Long cid, String uid, String code) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .pathSegment("purchasing/grn", code)
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<GrnHeaderDTO> getByCodes(Long cid, String uid, Set<String> codes) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/purchasing/grn/get-by-codes")
                .toUriString();

        return exchange(URI, HttpMethod.POST, codes, createHeader(RequestContext.of(cid, uid)), new ParameterizedTypeReference<>() {
                }, false
        );
    }

}
