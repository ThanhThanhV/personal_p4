package com.xdp.po.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.repository.GrTransactionRepo;
import com.xdp.scm_po.sdk.dto.GrTransactionDTO;
import com.xdp.scm_po.sdk.dto.request.GrRequest;
import com.xdp.scm_po.sdk.dto.response.GrResponse;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GrTransactionCacheService {

    private final RedissonClient redissonClient;
    private final GrTransactionRepo repo;
    private final ObjectMapper objectMapper;

    private static final String GRN_TRANSACTION_CACHE_PREFIX = "scm-po:gr-transaction:";
    private static final long CACHE_TTL_HOURS = 6;

    // =========================
    // Generate cache keys
    // =========================
    private String genCacheKeyForTransactions(Long companyId, Set<Long> transactionIds) {
        String ids = (transactionIds == null || transactionIds.isEmpty())
                ? "empty"
                : transactionIds.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
        return "transactions=" + ids;
    }

    private String genCacheKeyForHeaders(Long companyId, Set<Long> headerIds) {
        String ids = (headerIds == null || headerIds.isEmpty())
                ? "empty"
                : headerIds.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
        return "headers=" + ids;
    }

    private String genCacheKeyForResponse(Long companyId, Set<Long> headerIds, Set<Long> transactionIds) {
        return GRN_TRANSACTION_CACHE_PREFIX + "response:" + companyId + ":"
                + genCacheKeyForHeaders(companyId, headerIds) + ":"
                + genCacheKeyForTransactions(companyId, transactionIds);
    }

    // =========================
    // Get List By (Cache + DB)
    // =========================
    @Transactional(readOnly = true)
    public GrResponse getListBy(RequestContext context, GrRequest request) {
        if (ObjectUtils.isEmpty(request)) {
            return GrResponse.builder().build();
        }

        String cacheKey = genCacheKeyForResponse(
                context.getCompanyId(),
                request.getHeaderIds(),
                request.getTransactionIds()
        );

        RBucket<String> bucket = redissonClient.getBucket(cacheKey);

        try {
            // 1. Check cache
            if (bucket.isExists()) {
                return objectMapper.readValue(bucket.get(), GrResponse.class);
            }

            // 2. Query DB
            Set<Long> headerIds = Optional.ofNullable(request.getHeaderIds()).filter(set -> !set.isEmpty()).orElse(Set.of(-1L));
            Set<Long> transactionIds = Optional.ofNullable(request.getTransactionIds()).filter(set -> !set.isEmpty()).orElse(Set.of(-1L));

            if (headerIds.equals(Set.of(-1L)) && transactionIds.equals(Set.of(-1L))) {
                return GrResponse.builder().build();
            }

            List<GrTransactionDTO> byHeaderDTOs = repo
                    .getListDataByHeaderIds(context.getCompanyId(), -1L, headerIds)
                    .toList();

            List<GrTransactionDTO> byTransactionDTOs;

            if (ObjectUtils.isNotEmpty(byHeaderDTOs) && ObjectUtils.isNotEmpty(transactionIds)) {
                // Lay transaction tu byHeader truoc
                Set<Long> existingIds = byHeaderDTOs.stream()
                        .map(GrTransactionDTO::getId)
                        .collect(Collectors.toSet());

                List<GrTransactionDTO> foundDTOs = byHeaderDTOs.stream()
                        .filter(dto -> transactionIds.contains(dto.getId()))
                        .toList();

                // Lay cac transactionIds con thieu
                Set<Long> missingIds = transactionIds.stream()
                        .filter(id -> !existingIds.contains(id))
                        .collect(Collectors.toSet());

                List<GrTransactionDTO> missingDTOs = missingIds.isEmpty()
                        ? List.of()
                        : repo.getListDataByTransactionIds(context.getCompanyId(), -1L, missingIds).toList();

                byTransactionDTOs = new ArrayList<>(foundDTOs);
                byTransactionDTOs.addAll(missingDTOs);
            } else {
                byTransactionDTOs = (ObjectUtils.isEmpty(transactionIds))
                        ? List.of()
                        : repo.getListDataByTransactionIds(context.getCompanyId(), -1L, transactionIds).toList();
            }

            // 3. Build response
            GrResponse response = GrResponse.builder()
                    .listByHeaderIds(byHeaderDTOs)
                    .listByTransactionIds(byTransactionDTOs)
                    .build();

            // 4. Put to cache
            bucket.set(objectMapper.writeValueAsString(response), CACHE_TTL_HOURS, TimeUnit.HOURS);

            return response;

        } catch (Exception e) {
            // Fallback: loi cache thi tra rong (hoac log + fallback DB)
            return GrResponse.builder().build();
        }
    }

    // =========================
    // Clear cache when update/delete
    // =========================
    public void clearPoCache(Long companyId) {
        String pattern = GRN_TRANSACTION_CACHE_PREFIX + "response:" + companyId + ":*";
        redissonClient.getKeys().getKeysByPattern(pattern)
                .forEach(k -> redissonClient.getBucket(k).delete());
    }

}
