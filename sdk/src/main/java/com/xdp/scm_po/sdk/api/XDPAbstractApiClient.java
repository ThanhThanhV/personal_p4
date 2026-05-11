package com.xdp.scm_po.sdk.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.utils.ApplicationConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.RestClient;

import java.util.Collections;
import java.util.List;

@Slf4j
public abstract class XDPAbstractApiClient {

    protected final RestClient restClient;

    protected XDPAbstractApiClient(RestClient restClient) {
        this.restClient = restClient;
    }

    protected HttpHeaders createDefaultHeaders(RequestContext context, String key) {
        HttpHeaders headers = new HttpHeaders();

        headers.set("cid", String.valueOf(context.getCompanyId()));
        headers.set("uid", ObjectUtils.isEmpty(context.getRequester()) ? "system" : context.getRequester());
        headers.set("key", key);
        headers.setAcceptLanguageAsLocales(List.of(LocaleContextHolder.getLocale()));

        return headers;
    }

    protected void exchange(
            String url,
            HttpMethod method,
            Object body,
            HttpHeaders headers
    ) {
        try {
            RestClient.RequestBodySpec spec = restClient
                    .method(method)
                    .uri(url)
                    .headers(h -> h.addAll(headers));

            if (ObjectUtils.isNotEmpty(body)) {
                spec.body(body);
            }

            spec.retrieve()
                    .toBodilessEntity();

        } catch (Exception e) {
            logError(url, e);
            throw new RuntimeException(getErrorMessage(e.getMessage()), e);
        }
    }

    protected <T> T exchange(
            String url,
            HttpMethod method,
            Object body,
            HttpHeaders headers,
            ParameterizedTypeReference<BaseResponse<T>> typeRef,
            boolean isThrow
    ) {
        try {
            RestClient.RequestBodySpec spec = restClient
                    .method(method)
                    .uri(url)
                    .headers(h -> h.addAll(headers));

            if (ObjectUtils.isNotEmpty(body)) {
                spec.body(body);
            }

            BaseResponse<T> base = spec.retrieve()
                    .body(typeRef);

            if (ObjectUtils.isEmpty(base) || ObjectUtils.isEmpty(base.getData())) {
                if (isThrow) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.not_found_data);
                }
                return null;
            }

            return base.getData();

        } catch (Exception e) {
            logError(url, e);

            if (isThrow) {
                throw new RuntimeException(getErrorMessage(e.getMessage()), e);
            }

            return null;
        }
    }

    protected <T> List<T> exchangeList(
            String url,
            HttpMethod method,
            Object body,
            HttpHeaders headers,
            ParameterizedTypeReference<BaseResponse<List<T>>> typeRef,
            boolean isThrow
    ) {
        try {
            RestClient.RequestBodySpec spec = restClient
                    .method(method)
                    .uri(url)
                    .headers(h -> h.addAll(headers));

            if (ObjectUtils.isNotEmpty(body)) {
                spec.body(body);
            }

            BaseResponse<List<T>> base = spec.retrieve()
                    .body(typeRef);

            if (ObjectUtils.isEmpty(base) || CollectionUtils.isEmpty(base.getData())) {
                return Collections.emptyList();
            }

            return base.getData();

        } catch (Exception e) {
            logError(url, e);

            if (isThrow) {
                throw new RuntimeException(getErrorMessage(e.getMessage()), e);
            }

            return Collections.emptyList();
        }
    }

    protected void logError(String url, Exception e) {
        LoggerFactory.getLogger(this.getClass())
                .error(
                        "---> [SCM-PO-Service] - [XDPAbstractApiClient] ---> Call API: [{}], Message Error: [{}]",
                        url,
                        e.getMessage(),
                        e
                );
    }

    protected String getErrorMessage(String message) {
        if (ObjectUtils.isEmpty(message)) {
            return "Call API error";
        }

        String errorMessage = message;

        int startIndex = message.indexOf("{");
        int endIndex = message.lastIndexOf("}") + 1;

        if (startIndex != -1 && endIndex > startIndex) {
            String jsonString = message.substring(startIndex, endIndex);

            try {
                ObjectMapper objectMapper = new ObjectMapper();
                JsonNode jsonNode = objectMapper.readTree(jsonString);

                if (jsonNode.has("message")) {
                    errorMessage = jsonNode.get("message").asText();
                }

            } catch (Exception ex) {
                log.error("---> Error parsing JSON message: {}", ex.getMessage());
            }
        }

        return errorMessage;
    }

}