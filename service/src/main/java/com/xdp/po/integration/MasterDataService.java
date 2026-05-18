package com.xdp.po.integration;

import com.xdp.lib.dto.BaseResponse;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.utils.HttpUtils;
import com.xdp.lib.utils.StaticContextAccessor;
import com.xdp.po.dto.md.AssetDTO;
import com.xdp.po.dto.md.TransactionTypeDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.utils.DateUtils;
import io.vertx.core.json.JsonObject;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@Slf4j
public class MasterDataService {

    @Value("${nspace.service.md.url}")
    public String uri;

    @Value("${nspace.service.md.headers}")
    public String headers;

    private final Map<Long, Map<String, TransactionTypeDTO>> transactionTypeCache = new ConcurrentHashMap<>();
    private final Map<Long, Map<String, AssetDTO>> assetCache = new ConcurrentHashMap<>();

    @Getter
    public enum ContextPath {
        TRANSACTION_TYPE("/transaction-type/list?status=1"),
        ASSET("/erp/asset/info-by-status?status=1"),
        PERIOD_IS_OPEN("/erp/period/check-period-is-open"),
        TRANSACTION_TYPE_LIST("/erp/transaction-type/list?status=1");

        private final String path;

        ContextPath(String path) {
            this.path = path;
        }
    }

    public Boolean checkPeriodIsOpen(RequestContext context, String module, Instant instant, boolean isThrow) {
        try {
            ApplicationConstants.MODULE_ID moduleType = ApplicationConstants.MODULE_ID.valueOf(module);

            String url = String.format(
                    "%s%s?moduleId=%d&date=%s",
                    this.uri,
                    ContextPath.PERIOD_IS_OPEN.getPath(),
                    moduleType.getValue(),
                    DateUtils.format(Date.from(instant), DateUtils.PATTERN_DATE_FORMAT_DMY)
            );

            JsonObject headersJson = new JsonObject(headers)
                    .put("cid", context.getCompanyId())
                    .put("uid", context.getRequester());

            BaseResponse<Boolean> response = HttpUtils.internalGetRequest(url, headersJson, Boolean.class);

            // false = đóng kỳ hoặc API trả null/false
            boolean result = Boolean.TRUE.equals(response.getData());

            if (isThrow && !result) {
                throw new BusinessException(ApplicationConstants.ValidationCode.data_has_closed_period);
            }

            return result;

        } catch (Exception ex) {
            log.error("---> Error while checking period open: {}", ex.getMessage(), ex);

            if (isThrow) {
                // Lỗi API cũng coi là đóng kỳ
                throw new BusinessException(ApplicationConstants.ValidationCode.data_has_closed_period, ex);
            }

            return false; // không throw thì trả đóng kỳ
        }
    }

    public AssetDTO getAsset(RequestContext context, String id) {
        return getByCode(context, assetCache, ContextPath.ASSET.getPath(), id, "id", AssetDTO.class);
    }

    public static AssetDTO getAssetById(RequestContext context, Long id) {
        return StaticContextAccessor.getBean(MasterDataService.class).getAsset(context, String.valueOf(id));
    }

    private <T> T getByCode(RequestContext context, Map<Long, Map<String, T>> cached, String path, String code, String key, Class<T> clazz) {
        if (!cached.containsKey(context.getCompanyId())) {
            cached.putAll(Objects.requireNonNull(fetch(context, path, key, clazz)));
        }
        Map<String, T> result = cached.get(context.getCompanyId());
        if (result == null || !result.containsKey(code)) {
            cached.putAll(Objects.requireNonNull(fetch(context, path, key, clazz)));
        }
        if (result != null && result.containsKey(code)) {
            return result.get(code);
        }
        return null;
    }

    private <T> Map<Long, Map<String, T>> fetch(RequestContext requestContext, String path, String key, Class<T> clazz) {
        try {
            Map<Long, Map<String, T>> results = new ConcurrentHashMap<>();
            String url = this.uri + path;
            JsonObject headerRequest = new JsonObject(headers);
            headerRequest.put("cid", requestContext.getCompanyId());
            headerRequest.put("uid", requestContext.getRequester());
            BaseResponse<?> baseResponse = HttpUtils.internalGetRequest(url, headerRequest, List.class);
            if (baseResponse.isSuccess()) {
                List<Map<String, Object>> raws = (List) baseResponse.getData();
                if (raws != null && !raws.isEmpty()) {
                    Map<String, T> data = new HashMap<>();
                    raws.forEach(item -> {
                        if (item.containsKey(key)) {
                            data.put(item.get(key).toString(), new JsonObject(item).mapTo(clazz));
                        }
                    });
                    results.put(requestContext.getCompanyId(), data);
                }
                return results;
            } else {
                throw new Exception(baseResponse.getMessage());
            }
        } catch (Exception ex) {
            log.error("Error when get from master data: {}", ex.getMessage());
        }
        return null;
    }

    public TransactionTypeDTO getTransactionType(RequestContext context, String code) {
        Map<String, TransactionTypeDTO> result = new ConcurrentHashMap<>();
        if (transactionTypeCache.containsKey(context.getCompanyId())) {
            result = transactionTypeCache.get(context.getCompanyId());
        } else {
            result = fetchTransactionType(context);
        }
        if (result != null && result.containsKey(code)) {
            return result.get(code);
        }
        return null;
    }

    private Map<String, TransactionTypeDTO> fetchTransactionType(RequestContext requestContext) {
        try {
            Map<String, TransactionTypeDTO> results = new ConcurrentHashMap<>();
            String url = this.uri + ContextPath.TRANSACTION_TYPE.getPath();
            JsonObject headerRequest = new JsonObject(headers);
            headerRequest.put("cid", requestContext.getCompanyId());
            headerRequest.put("uid", requestContext.getRequester());
            BaseResponse<?> baseResponse = HttpUtils.internalGetRequest(url, headerRequest, List.class);
            if (baseResponse.isSuccess()) {
                List<Map<String, Object>> data = (List) baseResponse.getData();
                if (data != null && !data.isEmpty()) {
                    List<TransactionTypeDTO> transactionTypes = TransactionTypeDTO.of(data);
                    results = transactionTypes.stream().collect(Collectors.toMap(TransactionTypeDTO::getCode, item -> item));
                    transactionTypeCache.put(requestContext.getCompanyId(), results);
                    return results;
                }
                return null;
            } else {
                throw new Exception(baseResponse.getMessage());
            }
        } catch (Exception ex) {
            log.error("Error when get from master data: {}", ex.getMessage());
        }
        return null;
    }

    public Map<String, TransactionTypeDTO> fetchTransactionTypeList(RequestContext requestContext) {
        try {
            Map<String, TransactionTypeDTO> results = new ConcurrentHashMap<>();
            String url = this.uri + ContextPath.TRANSACTION_TYPE_LIST.getPath();
            JsonObject headerRequest = new JsonObject(headers);
            headerRequest.put("cid", requestContext.getCompanyId());
            headerRequest.put("uid", requestContext.getRequester());
            BaseResponse<?> baseResponse = HttpUtils.internalGetRequest(url, headerRequest, List.class);
            if (baseResponse.isSuccess()) {
                List<Map<String, Object>> data = (List) baseResponse.getData();
                if (data != null && !data.isEmpty()) {
                    List<TransactionTypeDTO> transactionTypes = TransactionTypeDTO.of(data);
                    results = transactionTypes.stream().collect(Collectors.toMap(TransactionTypeDTO::getCode, item -> item));
                    transactionTypeCache.put(requestContext.getCompanyId(), results);
                    return results;
                }
                return null;
            } else {
                throw new Exception(baseResponse.getMessage());
            }
        } catch (Exception ex) {
            log.error("Error when get from master data: {}", ex.getMessage());
        }
        return null;
    }

    /*private <T> T getCached(
            RequestContext ctx,
            Map<Long, Map<String, T>> cache,
            String path,
            String code,
            String keyField,
            Class<T> clazz
    ) {
        Long cid = ctx.getCompanyId();

        Map<String, T> companyCache = cache.computeIfAbsent(cid, c -> fetch(ctx, path, keyField, clazz));

        T value = companyCache.get(code);
        if (value != null) return value;

        // retry fetch if key not found
        companyCache = fetch(ctx, path, keyField, clazz);
        cache.put(cid, companyCache);

        return companyCache.get(code);
    }

    private <T> Map<String, T> fetch(
            RequestContext context,
            String path,
            String keyField,
            Class<T> clazz
    ) {
        String url = uri + path;

        try {
            JsonObject headerRequest = new JsonObject(headers)
                    .put("cid", context.getCompanyId())
                    .put("uid", context.getRequester());

            BaseResponse<?> response = HttpUtils.internalGetRequest(url, headerRequest, List.class);

            if (!response.isSuccess())
                throw new RuntimeException(response.getMessage());

            List<Map<String, Object>> rows = (List<Map<String, Object>>) response.getData();
            if (ObjectUtils.isEmpty(rows)) return Collections.emptyMap();

            Map<String, T> data = new HashMap<>();
            for (Map<String, Object> item : rows) {
                Object keyValue = item.get(keyField);
                if (keyValue != null) {
                    T mapped = new JsonObject(item).mapTo(clazz);
                    data.put(keyValue.toString(), mapped);
                }
            }

            return data;
        } catch (Exception ex) {
            log.error("---> Error fetch master data {}: {}", path, ex.getMessage(), ex);
            return Collections.emptyMap();
        }
    }*/

}
