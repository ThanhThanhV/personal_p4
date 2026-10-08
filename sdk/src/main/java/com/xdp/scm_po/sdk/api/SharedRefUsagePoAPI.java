package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.PoGrInvUsageDTO;
import com.xdp.scm_po.sdk.dto.RefUsagePoDTO;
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
public class SharedRefUsagePoAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedRefUsagePoAPI(RestClient restClient) {
        super(restClient);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    /** Khong bo qua loi nguon/usage vi luong kha dung phai dua tren du lieu PO day du. */
    public List<RefUsagePoDTO> inventoryUsages(RequestContext context, Set<String> codes) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/ref-usage/inventory-usages")
                .toUriString();
        return exchangeList(uri, HttpMethod.POST, codes, createHeader(context),
                new ParameterizedTypeReference<>() {
                }, true);
    }

    public List<PoGrInvUsageDTO> getPoGrInvUsages(RequestContext context, Set<String> grHeaderCodes) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/ref-usage/po-gr-inv-usages")
                .toUriString();

        return exchangeList(URI, HttpMethod.POST, grHeaderCodes, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public void processSaveOther(RequestContext context, List<RefUsagePoDTO> DTOs) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/ref-usage/process-save/other")
                .toUriString();

        exchange(URI, HttpMethod.POST, DTOs, createHeader(context));
    }

    public void validateOther(RequestContext context, List<RefUsagePoDTO> usages) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/ref-usage/validate/other").toUriString();
        exchange(uri, HttpMethod.POST, usages, createHeader(context));
    }

    public void releaseOther(RequestContext context, List<RefUsagePoDTO> usages) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/ref-usage/release/other").toUriString();
        exchange(uri, HttpMethod.PUT, usages, createHeader(context));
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
