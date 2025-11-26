/*
package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_inv.sdk.api.XDPAbstractApiClient;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_po.sdk.dto.RefUsageDTO;
import com.xdp.scm_po.sdk.dto.request.RefUsageRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;

@Service
public class SharedRefUsageAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedRefUsageAPI(RestTemplateBuilder builder) {
        super(builder);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public Map<String, RefUsageDTO> getDataByMap(RequestContext context, RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request) {
        String url = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/ref-usage/get-data-by-map")
                .toUriString();
        return exchange(url, HttpMethod.POST, request, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public Map<Long, List<InfoMessageDTO>> processCheck(RequestContext context, RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/ref-usage/process-check")
                .toUriString();

        return exchange(URI, HttpMethod.POST, request, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public Map<Long, List<InfoMessageDTO>> processProcess(RequestContext context, RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/ref-usage/process-process")
                .toUriString();

        return exchange(URI, HttpMethod.PUT, request, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public Map<Long, List<InfoMessageDTO>> processCancel(RequestContext context, RefUsageRequest<BaseTransactionDTO, BaseTransactionDTO> request) {
        String URI = UriComponentsBuilder
                .fromHttpUrl(this.scmPoServiceURL)
                .path("/ref-usage/process-cancel")
                .toUriString();

        return exchange(URI, HttpMethod.PUT, request, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

}
*/
