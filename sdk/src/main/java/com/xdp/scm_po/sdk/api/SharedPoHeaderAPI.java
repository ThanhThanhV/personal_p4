package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import com.xdp.scm_po.sdk.dto.PoOpenSupplyDTO;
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
public class SharedPoHeaderAPI extends XDPAbstractApiClient {

    @Value("${nspace.service.scm-po.URL:nothing}")
    private String scmPoServiceURL;

    @Value("${nspace.service.scm-po.key:nothing}")
    private String scmPoServiceKey;

    public SharedPoHeaderAPI(RestClient restClient) {
        super(restClient);
    }

    private HttpHeaders createHeader(RequestContext context) {
        return createDefaultHeaders(context, scmPoServiceKey);
    }

    public PoHeaderDTO getByCode(RequestContext context, String code) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .pathSegment("po-header", "get-by-code", code)
                .toUriString();

        return exchange(URI, HttpMethod.GET, null, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    public List<PoHeaderDTO> getByCodes(RequestContext context, Set<String> codes) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/po-header/get-by-codes")
                .toUriString();
        return exchange(URI, HttpMethod.POST, codes, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

    // Tim cac dong PO dang mo (da duyet, chua dong, con SL chua nhan) theo danh sach ma Item -
    // dung de cac service khac gop Total Supply nguon PO ma khong can biet truoc ma PO.
    public List<PoOpenSupplyDTO> findOpenSupplyByItemCodes(RequestContext context, Set<String> itemCodes) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/po-header/open-supply/by-items")
                .toUriString();
        return exchange(URI, HttpMethod.POST, itemCodes, createHeader(context), new ParameterizedTypeReference<>() {
                }, false
        );
    }

}
