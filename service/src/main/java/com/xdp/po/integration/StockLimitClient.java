package com.xdp.po.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.GrTransactionDTO;
import com.xdp.po.dto.response.StockLimitInfoResponse;
import com.xdp.po.dto.response.StockLimitResult;
import com.xdp.po.service.external.AbstractExternalApiClient;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.search.ItemWarehouseSearch;
import java.util.List;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@RegisterReflectionForBinding({StockLimitResult.class, StockLimitResult.Violation.class, StockLimitInfoResponse.class, StockLimitResult.Snapshot.class})
@Component
public class StockLimitClient extends AbstractExternalApiClient {
    @Value("${nspace.service.scm-inv.URL:nothing}")
    private String url;
    @Value("${nspace.service.scm-inv.key:nothing}")
    private String key;

    public StockLimitClient(RestClient restClient, ObjectMapper objectMapper, MessageSource messages) {
        super(restClient, objectMapper, messages);
    }

    public StockLimitResult.Snapshot snapshot(RequestContext context, ItemWarehouseSearch search) {
        return fetch(context, "Inventory", url, key, "/stock-limit/context", HttpMethod.POST, search,
                new ParameterizedTypeReference<StockLimitResult.Snapshot>() { });
    }

    public StockLimitResult maximum(RequestContext context, List<GrTransactionDTO> lines) {
        return fetch(context, "Inventory", url, key, "/stock-limit/validate-max", HttpMethod.POST,
                lines.stream().map(line -> BaseTransactionDTO.builder()
                        .checkId(line.getCheckId()).itemCode(line.getItemCode()).siteCode(line.getSiteCode())
                        .warehouseCode(line.getWarehouseCode()).unit(line.getUnit()).quantity(line.getQuantity())
                        .build()).toList(),
                new ParameterizedTypeReference<StockLimitResult>() { });
    }
}
