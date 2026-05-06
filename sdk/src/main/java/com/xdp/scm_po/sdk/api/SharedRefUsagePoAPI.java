package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

@Service
public class SharedRefUsagePoAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedRefUsagePoAPI(RestTemplateBuilder builder) {
        super(builder);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public void processSaveOther(RequestContext context, List<RefUsagePoDTO> DTOs) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/ref-usage/process-save/other")
                .toUriString();

        exchange(URI, HttpMethod.POST, DTOs, createHeader(context));
    }

    public void processCancelOther(RequestContext context, List<RefUsagePoDTO> DTOs) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/ref-usage/process-cancel/other")
                .toUriString();

        exchange(URI, HttpMethod.PUT, DTOs, createHeader(context));
    }

    public void processCancelRollbackOther(RequestContext context, List<RefUsagePoDTO> DTOs) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/ref-usage/process-cancel-rollback/other")
                .toUriString();

        exchange(URI, HttpMethod.PUT, DTOs, createHeader(context));
    }

}
