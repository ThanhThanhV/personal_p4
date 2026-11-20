package com.xdp.po.service.external;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.BaseState;
import com.xdp.po.utils.ApplicationConstants.ValidationCode;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Base gọi REST liên service theo contract BaseResponse, dùng chung cho các nghiệp vụ PO.
 *
 * <p>Lớp con chỉ xác định nguồn, endpoint, payload và kiểu data cần nhận. Base truyền context,
 * đọc envelope trước khi map data và giữ lỗi nghiệp vụ của nguồn. Không chứa query nghiệp vụ,
 * cache Redis hoặc retry ngầm vì caller phải tự quyết định tính an toàn khi gọi lại.</p>
 */
public abstract class AbstractExternalApiClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final MessageSource messages;

    protected AbstractExternalApiClient(RestClient restClient, ObjectMapper objectMapper, MessageSource messages) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.messages = messages;
    }

    /**
     * Một lần gọi HTTP, trả trực tiếp data theo kiểu generic của lớp con.
     *
     * <p>List rỗng là kết quả hợp lệ; thiếu data là lỗi contract, ngoại trừ kiểu Void dành cho
     * lệnh chỉ xác nhận thành công. Không chuyển lỗi nguồn thành null hoặc danh sách rỗng.</p>
     */
    protected final <T> T fetch(
            RequestContext context,
            String source,
            String baseUrl,
            String key,
            String path,
            HttpMethod method,
            Object body,
            ParameterizedTypeReference<T> dataType
    ) {
        String endpoint = method.name() + " " + path;

        try {
            String url = baseUrl.replaceAll("/+$", "") + "/" + path.replaceFirst("^/+", "");
            RestClient.RequestBodySpec call = restClient.method(method)
                    .uri(UriComponentsBuilder.fromUriString(url).build().toUriString())
                    .header("cid", context.getCompanyId().toString())
                    .header("uid", context.getRequester() == null ? "system" : context.getRequester())
                    .header("Accept-Language", LocaleContextHolder.getLocale().toLanguageTag())
                    .header("key", key);

            if (body != null) {
                call.body(body);
            }

            String responseBody = call.retrieve().body(String.class);
            if (responseBody == null || responseBody.isBlank()) {
                throw unavailable(source, endpoint, "empty_response", null);
            }

            // Envelope lỗi có thể chứa object validation thay vì kiểu data mong đợi.
            // Kiểm tra trạng thái trước để lỗi convert data không che mất thông báo của nguồn.
            BaseResponse<?> response = objectMapper.readValue(responseBody, BaseResponse.class);
            if (response == null) {
                throw unavailable(source, endpoint, "empty_response", null);
            }

            if (!BaseState.ResponseCode.SUCCESS.getCode().equals(response.getCode())) {
                throw upstreamFailure(source, endpoint, response, null);
            }

            if (Void.class.equals(dataType.getType())) {
                return null;
            }

            if (response.getData() == null) {
                throw unavailable(source, endpoint, "missing_data", null);
            }

            // Đọc data typed từ JSON gốc: convert qua Map/Object có thể làm số lượng lớn mất phần lẻ qua Double.
            return objectMapper.readerFor(objectMapper.constructType(dataType.getType()))
                    .at("/data").readValue(responseBody);
        } catch (BusinessException exception) {
            throw exception;
        } catch (RestClientResponseException exception) {
            // HTTP 4xx/5xx cũng có thể chứa envelope nghiệp vụ; giữ code/title/message nếu có.
            BaseResponse<?> response = readErrorEnvelope(exception);
            if (response != null) {
                throw upstreamFailure(source, endpoint, response, exception);
            }

            throw unavailable(source, endpoint, "http_error", exception, exception.getStatusCode().value());
        } catch (ResourceAccessException exception) {
            String reason = exception.getMostSpecificCause().getClass().getSimpleName();
            throw unavailable(source, endpoint, "connection_error", exception, reason);
        } catch (JsonProcessingException exception) {
            throw unavailable(source, endpoint, "invalid_response", exception);
        } catch (RuntimeException exception) {
            throw unavailable(source, endpoint, "invalid_response", exception);
        }
    }

    /** Giữ mã nguồn; chỉ dùng mã lỗi gọi service chung khi nguồn không cung cấp mã hợp lệ. */
    private BusinessException upstreamFailure(
            String source,
            String endpoint,
            BaseResponse<?> response,
            RuntimeException cause
    ) {
        String code = response.getCode();
        if (!hasText(code) || BaseState.ResponseCode.SUCCESS.getCode().equals(code)) {
            code = ValidationCode.data_error_when_call_service.getCode();
        }

        String detail = response.getMessage();
        if (!hasText(detail)) {
            detail = response.getTitle();
        }
        if (!hasText(detail)) {
            detail = sourceMessage("missing_error_message");
        }

        String title = hasText(response.getTitle())
                ? response.getTitle()
                : ValidationCode.data_error_when_call_service.getTitle();
        BusinessException failure = new BusinessException(
                code,
                title,
                "[" + source + "] " + endpoint + " [" + code + "]: " + detail,
                new Object[0]
        );
        if (cause != null) {
            failure.initCause(cause);
        }

        return failure;
    }

    private BaseResponse<?> readErrorEnvelope(RestClientResponseException exception) {
        try {
            BaseResponse<?> response = objectMapper.readValue(exception.getResponseBodyAsString(), BaseResponse.class);
            if (response == null
                    || (!hasText(response.getCode()) && !hasText(response.getMessage()) && !hasText(response.getTitle()))) {
                return null;
            }

            return response;
        } catch (JsonProcessingException parseFailure) {
            return null;
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** Dịch lỗi kỹ thuật chung; giữ cause để log nhưng không trả raw HTML, URL/key hoặc stack trace. */
    private BusinessException unavailable(
            String source,
            String endpoint,
            String reason,
            Throwable cause,
            Object... args
    ) {
        BusinessException failure = new BusinessException(
                ValidationCode.data_error_when_call_service,
                "[" + source + "]",
                endpoint + ": " + sourceMessage(reason, args)
        );
        if (cause != null) {
            failure.initCause(cause);
        }

        return failure;
    }

    private String sourceMessage(String reason, Object... args) {
        return messages.getMessage(
                "common.validate.external_service." + reason,
                args,
                LocaleContextHolder.getLocale()
        );
    }
}
