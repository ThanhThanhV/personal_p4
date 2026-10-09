package com.xdp.scm_po.sdk.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.PageResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BaseState;
import com.xdp.md.sdk.utils.ApplicationConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
public abstract class XDPAbstractApiClient {

    private static final ObjectMapper ERROR_MAPPER = new ObjectMapper();

    protected final RestClient restClient;

    protected XDPAbstractApiClient(RestClient restClient) {
        // Doc loi truoc converter data; giu nguyen converter/date/module cua RestClient caller.
        this.restClient = restClient.mutate()
                .requestInterceptor((request, body, execution) -> {
                    ClientHttpResponse response = execution.execute(request, body);
                    try {
                        byte[] bytes = response.getBody().readAllBytes();
                        checkErrorEnvelope(bytes);
                        return new BufferedResponse(response, bytes);
                    } catch (IOException | RuntimeException error) {
                        response.close();
                        throw error;
                    }
                })
                .build();
    }

    private void checkErrorEnvelope(byte[] bytes) throws IOException {
        if (bytes.length == 0) {
            return;
        }

        JsonNode envelope;
        try {
            envelope = ERROR_MAPPER.readTree(bytes);
        } catch (JsonProcessingException error) {
            // Body HTML/text/sai JSON van de HTTP handler va converter goc xu ly.
            return;
        }
        if (envelope == null || !envelope.isObject() || !envelope.hasNonNull("code")) {
            return;
        }

        String code = envelope.get("code").asText();
        if (!BaseState.ResponseCode.SUCCESS.getCode().equals(code)) {
            String message = errorMessage(envelope);
            throw new BusinessException(code, formatErrorMessage(message));
        }
    }

    private String errorMessage(JsonNode envelope) {
        String message = envelope.path("message").asText("");
        return message.isBlank() ? envelope.path("title").asText("") : message;
    }

    /** Tra lai cung body cho converter, khong chuyen response thanh cong bang mapper tu tao. */
    private record BufferedResponse(ClientHttpResponse delegate, byte[] bytes) implements ClientHttpResponse {
        @Override
        public HttpStatusCode getStatusCode() throws IOException {
            return delegate.getStatusCode();
        }

        @Override
        public String getStatusText() throws IOException {
            return delegate.getStatusText();
        }

        @Override
        public HttpHeaders getHeaders() {
            return delegate.getHeaders();
        }

        @Override
        public InputStream getBody() {
            return new ByteArrayInputStream(bytes);
        }

        @Override
        public void close() {
            delegate.close();
        }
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
            throw buildBusinessException(e);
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

            if (isThrow) {
                if (base == null || base.getCode() == null) {
                    throw new BusinessException(BaseState.ResponseCode.BAD_REQUEST.getCode(),
                            BaseState.getMessage(BaseState.ResponseCode.BAD_REQUEST.getCode()));
                }
                if (!base.isSuccess()) {
                    throw new BusinessException(base.getCode(), base.getMessage());
                }
            }

            if (ObjectUtils.isEmpty(base) || ObjectUtils.isEmpty(base.getData())) {
                if (isThrow) {
                    throw buildBusinessException(new BusinessException(ApplicationConstants.ValidationCode.not_found_data));
                }
                return null;
            }

            return base.getData();

        } catch (Exception e) {
            logError(url, e);

            if (isThrow) {
                throw buildBusinessException(e);
            }

            return null;
        }
    }

    /** Trang rong hop le can content=[]; response loi/sai contract khong duoc gia lam het nguon. */
    protected <T> PageResponse<T> exchangePage(
            String url,
            HttpMethod method,
            Object body,
            HttpHeaders headers,
            ParameterizedTypeReference<BaseResponse<PageResponse<T>>> typeRef
    ) {
        PageResponse<T> page = exchange(url, method, body, headers, typeRef, true);
        if (page.getContent() == null || page.getTotal() < 0) {
            throw buildBusinessException(new BusinessException(BaseState.ResponseCode.BAD_REQUEST.getCode(),
                    BaseState.getMessage(BaseState.ResponseCode.BAD_REQUEST.getCode())));
        }
        return page;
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

            // Strict caller can phan biet PO loi voi response thanh cong data=[].
            if (isThrow) {
                if (base == null || base.getCode() == null) {
                    throw new BusinessException(BaseState.ResponseCode.BAD_REQUEST.getCode(),
                            BaseState.getMessage(BaseState.ResponseCode.BAD_REQUEST.getCode()));
                }
                if (!base.isSuccess()) {
                    throw new BusinessException(base.getCode(), base.getMessage());
                }
                if (base.getData() == null) {
                    throw new BusinessException(BaseState.ResponseCode.NO_CONTENT.getCode(),
                            BaseState.getMessage(BaseState.ResponseCode.NO_CONTENT.getCode()));
                }
            }

            if (ObjectUtils.isEmpty(base) || CollectionUtils.isEmpty(base.getData())) {
                return Collections.emptyList();
            }

            return base.getData();

        } catch (Exception e) {
            logError(url, e);

            if (isThrow) {
                throw buildBusinessException(e);
            }

            return Collections.emptyList();
        }
    }

    protected <K, V> Map<K, V> exchangeMap(
            String url,
            HttpMethod method,
            Object body,
            HttpHeaders headers,
            ParameterizedTypeReference<BaseResponse<Map<K, V>>> typeRef,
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

            BaseResponse<Map<K, V>> base = spec.retrieve()
                    .body(typeRef);

            if (ObjectUtils.isEmpty(base) || ObjectUtils.isEmpty(base.getData())) {
                return Collections.emptyMap();
            }

            return base.getData();

        } catch (Exception e) {
            logError(url, e);

            if (isThrow) {
                throw buildBusinessException(e);
            }

            return Collections.emptyMap();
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

    protected String formatErrorMessage(String message) {
        if (ObjectUtils.isEmpty(message)) {
            return "[SCM-PO] Call API error";
        }
        if (message.startsWith("[SCM-PO]")) {
            return message;
        }
        return "[SCM-PO] " + message;
    }

    protected BusinessException buildBusinessException(Exception e) {
        if (e instanceof BusinessException be) {
            if (be.getMessage() != null && be.getMessage().startsWith("[SCM-PO]")) {
                return be;
            }
            String formattedMsg = formatErrorMessage(be.getMessage());
            BusinessException wrapped = ObjectUtils.isNotEmpty(be.getCode())
                    ? new BusinessException(be.getCode(), be.getTitle(), formattedMsg, be.getArgs())
                    : new BusinessException(formattedMsg);
            wrapped.initCause(be);
            return wrapped;
        }

        String rawString = e.getMessage();
        if (e instanceof RestClientResponseException resEx) {
            rawString = resEx.getResponseBodyAsString();
        }

        if (ObjectUtils.isNotEmpty(rawString)) {
            try {
                String jsonString = extractJson(rawString);
                ObjectMapper objectMapper = new ObjectMapper();
                JsonNode jsonNode = objectMapper.readTree(jsonString);

                String code = jsonNode.hasNonNull("code") ? jsonNode.get("code").asText() : null;
                String message = null;

                message = errorMessage(jsonNode);

                if (ObjectUtils.isNotEmpty(message)) {
                    String formattedMsg = formatErrorMessage(message);
                    return ObjectUtils.isNotEmpty(code)
                            ? new BusinessException(code, formattedMsg)
                            : new BusinessException(formattedMsg);
                }
            } catch (Exception ex) {
                log.error("---> Error parsing JSON response body: {}", ex.getMessage());
            }
        }

        String errorMessage = formatErrorMessage(getErrorMessage(rawString));
        return new BusinessException(errorMessage);
    }

    protected String getErrorMessage(String message) {
        if (ObjectUtils.isEmpty(message)) {
            return "Call API error";
        }

        try {
            String jsonString = extractJson(message);
            ObjectMapper objectMapper = new ObjectMapper();
            JsonNode jsonNode = objectMapper.readTree(jsonString);

            if (jsonNode.hasNonNull("message")) {
                return jsonNode.get("message").asText();
            }

            if (jsonNode.hasNonNull("title")) {
                return jsonNode.get("title").asText();
            }

            if (jsonNode.hasNonNull("code")) {
                return jsonNode.get("code").asText();
            }
        } catch (Exception ex) {
            log.warn("---> Cannot parse error response: {}", ex.getMessage());
        }

        return message;
    }

    protected String extractJson(String message) {
        if (ObjectUtils.isEmpty(message)) {
            return "";
        }
        int startIndex = message.indexOf("{");
        int endIndex = message.lastIndexOf("}") + 1;

        if (startIndex != -1 && endIndex > startIndex) {
            return message.substring(startIndex, endIndex);
        }

        return message;
    }

}
