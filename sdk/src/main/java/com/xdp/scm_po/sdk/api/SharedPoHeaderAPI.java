package com.xdp.scm_po.sdk.api;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;
import com.xdp.scm_po.sdk.dto.PoOpenSupplyDTO;
import com.xdp.scm_po.sdk.dto.PrOpenRequisitionDTO;
import com.xdp.scm_po.sdk.dto.request.PoCreateRequest;
import com.xdp.scm_po.sdk.dto.request.PrCreateRequest;
import com.xdp.scm_po.sdk.dto.response.PoCreateResponse;
import com.xdp.scm_po.sdk.dto.response.PrCreateResponse;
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
        return exchangeList(URI, HttpMethod.POST, codes, createHeader(context), new ParameterizedTypeReference<>() {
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
        return exchangeList(URI, HttpMethod.POST, itemCodes, createHeader(context), new ParameterizedTypeReference<>() {
                }, true // nghiem ngat: MRP phai phan biet scm-po loi voi ket qua rong
        );
    }

    // Dong PR con mo theo ma hang (MRP) - PR chua tu choi/huy/het han, chua dong, con SL chua dat tren PO da duyet.
    public List<PrOpenRequisitionDTO> findOpenRequisitionByItemCodes(RequestContext context, Set<String> itemCodes) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/pr-header/shared/open-requisition/by-items")
                .toUriString();
        return exchangeList(URI, HttpMethod.POST, itemCodes, createHeader(context), new ParameterizedTypeReference<>() {
                }, true // nghiem ngat: MRP phai phan biet scm-po loi voi ket qua rong
        );
    }

    // Tao moi 1 de xuat mua (PR) - goi PrHeaderController.createV2 (POST /pr-header/create).
    // Nem exception (isThrow = true) khi goi API that bai de caller (vd MrpProposalService) bat
    // duoc va giu nguyen trang thai PENDING_EXTERNAL thay vi coi nhu da tao thanh cong.
    public PrCreateResponse createPr(RequestContext context, PrCreateRequest request) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/pr-header/create")
                .toUriString();
        return exchange(URI, HttpMethod.POST, request, createHeader(context), new ParameterizedTypeReference<>() {
                }, true
        );
    }

    // Tao moi PO, dong bo tu ebidding service
    public PoCreateResponse createPo(RequestContext context, PoCreateRequest request) {
        String URI = UriComponentsBuilder
                .fromUriString(this.scmPoServiceURL)
                .path("/po-header/create")
                .toUriString();
        return exchange(URI, HttpMethod.POST, request, createHeader(context), new ParameterizedTypeReference<>() {
                }, true
        );
    }

    public void validatePo(RequestContext context, PoCreateRequest request) {
        String uri = UriComponentsBuilder.fromUriString(scmPoServiceURL)
                .path("/po-header/validate").toUriString();
        exchange(uri, HttpMethod.POST, request, createHeader(context));
    }

}
