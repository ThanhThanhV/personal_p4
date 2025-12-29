package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.RefUsageOtherDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@Service
public class SharedRefUsageOtherAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedRefUsageOtherAPI(RestTemplateBuilder builder) {
        super(builder);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public void processSaveOther(RequestContext context, List<RefUsageOtherDTO> DTOs, boolean isThrow) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/ref-usage/process-save/other")
                .toUriString();

        exchange(URI, HttpMethod.POST, DTOs, createHeader(context), new ParameterizedTypeReference<>() {
                }, isThrow
        );
    }

    public void processCancelOther(RequestContext context, List<RefUsageOtherDTO> DTOs, boolean isThrow) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/ref-usage/process-cancel/other")
                .toUriString();

        exchange(URI, HttpMethod.PUT, DTOs, createHeader(context), new ParameterizedTypeReference<>() {
                }, isThrow
        );
    }

}
