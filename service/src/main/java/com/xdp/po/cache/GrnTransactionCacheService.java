package com.xdp.po.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.repository.GrnTransactionRepo;
import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
import com.xdp.scm_po.sdk.dto.request.GrnRequest;
import com.xdp.scm_po.sdk.dto.response.GrnResponse;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GrnTransactionCacheService {

    private final RedissonClient redissonClient;
    private final GrnTransactionRepo repo;
    private final ObjectMapper objectMapper;

    private static final String GRN_TRANSACTION_CACHE_PREFIX = "scm-po:grn:";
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
    public GrnResponse getListBy(RequestContext context, GrnRequest request) {
        if (ObjectUtils.isEmpty(request)) {
            return GrnResponse.builder().build();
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
                return objectMapper.readValue(bucket.get(), GrnResponse.class);
            }

            // 2. Query DB
            Set<Long> headerIds = request.getHeaderIds();
            Set<Long> transactionIds = request.getTransactionIds();

            List<GrnTransactionDTO> byHeaderDTOs = repo
                    .getGrnTransactionDTOsBy(context.getCompanyId(), -1L, Set.of(-1L), headerIds, -1)
                    .toList();

            List<GrnTransactionDTO> byTransactionDTOs;

            if (!byHeaderDTOs.isEmpty() && ObjectUtils.isNotEmpty(transactionIds)) {
                // Lay transaction tu byHeader truoc
                Set<Long> existingIds = byHeaderDTOs.stream()
                        .map(GrnTransactionDTO::getId)
                        .collect(Collectors.toSet());

                List<GrnTransactionDTO> foundDTOs = byHeaderDTOs.stream()
                        .filter(dto -> transactionIds.contains(dto.getId()))
                        .toList();

                // Lay cac transactionIds con thieu
                Set<Long> missingIds = transactionIds.stream()
                        .filter(id -> !existingIds.contains(id))
                        .collect(Collectors.toSet());

                List<GrnTransactionDTO> missingDTOs = missingIds.isEmpty()
                        ? List.of()
                        : repo.getGrnTransactionDTOsBy(context.getCompanyId(), -1L, missingIds, Set.of(-1L), -1).toList();

                byTransactionDTOs = new ArrayList<>(foundDTOs);
                byTransactionDTOs.addAll(missingDTOs);
            } else {
                byTransactionDTOs = (transactionIds == null || transactionIds.isEmpty())
                        ? List.of()
                        : repo.getGrnTransactionDTOsBy(context.getCompanyId(), -1L, transactionIds, Set.of(-1L), -1).toList();
            }

            // 3. Build response
            GrnResponse response = GrnResponse.builder()
                    .listByHeaderIds(byHeaderDTOs)
                    .listByTransactionIds(byTransactionDTOs)
                    .build();

            // 4. Put to cache
            bucket.set(objectMapper.writeValueAsString(response), CACHE_TTL_HOURS, TimeUnit.HOURS);

            return response;

        } catch (Exception e) {
            // Fallback: loi cache thi tra rong (hoac log + fallback DB)
            return GrnResponse.builder().build();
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
