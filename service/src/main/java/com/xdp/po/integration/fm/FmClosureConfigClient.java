package com.xdp.po.integration.fm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.fm.sdk.api.SharedFmSupportAPI;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.service.external.AbstractExternalApiClient;
import org.springframework.context.MessageSource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * SDK FM quy response rỗng/data null về false; đóng chứng từ dùng base kiểm envelope tường minh.
 */
@Service
public class FmClosureConfigClient extends AbstractExternalApiClient {
    private final SharedFmSupportAPI support;

    public FmClosureConfigClient(RestClient client, ObjectMapper mapper, MessageSource messages,
                                 SharedFmSupportAPI support) {
        super(client, mapper, messages);
        this.support = support;
    }

    public boolean isEnabled(RequestContext context, String application) {
        String path = UriComponentsBuilder.fromPath("").pathSegment("support", "check-config-fm", application)
                .build().encode().toUriString();
        return fetch(context, "FM", support.fmServiceURL, support.fmServiceKey, path, HttpMethod.GET, null,
                new ParameterizedTypeReference<Boolean>() {
                });
    }
}
