package com.xdp.po.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.scm_po.sdk.dto.response.BaseDeliveryTerms;
import com.xdp.po.repository.DeliveryTermsRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RMap;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Redis Cache Service for BaseDeliveryTerms
 * Provides caching functionality for BaseDeliveryTerms objects with fallback to database
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Deprecated(since = "4.0.21", forRemoval = true)
public class DeliveryTermsCacheService {

    private final RedissonClient redissonClient;

    private final DeliveryTermsRepo deliveryTermsRepo;

    private final ObjectMapper objectMapper;

    // Cache prefixes
    private static final String DELIVERY_TERMS_CACHE_PREFIX = "delivery:";

    // Cache TTL
    private static final long CACHE_TTL_HOURS = 24; // 24 hours

    /**
     * Generate cache key for BaseDeliveryTerms
     */
    public String generateCacheKey(Long companyId, Long deliveryTermsId) {
        return DELIVERY_TERMS_CACHE_PREFIX + companyId + ":" + deliveryTermsId;
    }

    /**
     * Get BaseDeliveryTerms from cache by ID
     */
    public Optional<BaseDeliveryTerms> getFromCache(Long companyId, Long deliveryTermsId) {
        try {
            String cacheKey = generateCacheKey(companyId, deliveryTermsId);
            RMap<String, String> cache = redissonClient.getMap(DELIVERY_TERMS_CACHE_PREFIX);
            String cachedValue = cache.get(cacheKey);

            if (cachedValue != null) {
                BaseDeliveryTerms deliveryTerms = objectMapper.readValue(cachedValue, BaseDeliveryTerms.class);
                log.debug("Cache hit for delivery terms: {}:{}", companyId, deliveryTermsId);
                return Optional.of(deliveryTerms);
            }

            log.debug("Cache miss for delivery terms: {}:{}", companyId, deliveryTermsId);
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Failed to get delivery terms from cache: {}:{}", companyId, deliveryTermsId, e);
            return Optional.empty();
        }
    }

    /**
     * Put BaseDeliveryTerms to cache
     */
    public void putToCache(Long companyId, BaseDeliveryTerms deliveryTerms) {
        try {
            String cacheKey = generateCacheKey(companyId, deliveryTerms.getId());
            String jsonValue = objectMapper.writeValueAsString(deliveryTerms);

            RMap<String, String> cache = redissonClient.getMap(DELIVERY_TERMS_CACHE_PREFIX);
            cache.put(cacheKey, jsonValue);
            cache.expire(CACHE_TTL_HOURS, TimeUnit.HOURS);

            log.debug("Cached delivery terms: {}:{}", companyId, deliveryTerms.getId());
        } catch (Exception e) {
            log.warn("Failed to put delivery terms to cache: {}:{}", companyId, deliveryTerms.getId(), e);
        }
    }

    /**
     * Put multiple BaseDeliveryTerms to cache
     */
    public void putMultipleToCache(Long companyId, List<BaseDeliveryTerms> deliveryTermsList) {
        try {
            RMap<String, String> cache = redissonClient.getMap(DELIVERY_TERMS_CACHE_PREFIX);
            Map<String, String> cacheData = new HashMap<>();

            for (BaseDeliveryTerms deliveryTerms : deliveryTermsList) {
                String cacheKey = generateCacheKey(companyId, deliveryTerms.getId());
                String jsonValue = objectMapper.writeValueAsString(deliveryTerms);
                cacheData.put(cacheKey, jsonValue);
            }

            if (!cacheData.isEmpty()) {
                cache.putAll(cacheData);
                cache.expire(CACHE_TTL_HOURS, TimeUnit.HOURS);
                log.debug("Cached {} delivery terms for company: {}", deliveryTermsList.size(), companyId);
            }
        } catch (Exception e) {
            log.warn("Failed to put multiple delivery terms to cache for company: {}", companyId, e);
        }
    }

    /**
     * Get BaseDeliveryTerms by IDs with fallback to database
     */
    public List<BaseDeliveryTerms> getDeliveryTermsByIds(Long companyId, Set<Long> deliveryTermsIds) {
        if (deliveryTermsIds == null || deliveryTermsIds.isEmpty()) {
            return new ArrayList<>();
        }

        List<BaseDeliveryTerms> result = new ArrayList<>();
        Set<Long> missingIds = new HashSet<>();

        // Step 1: Try to get from cache
        for (Long deliveryTermsId : deliveryTermsIds) {
            Optional<BaseDeliveryTerms> cached = getFromCache(companyId, deliveryTermsId);
            if (cached.isPresent()) {
                result.add(cached.get());
            } else {
                missingIds.add(deliveryTermsId);
            }
        }

        // Step 2: Fetch missing from database
        if (!missingIds.isEmpty()) {
            log.debug("Cache miss for {} delivery terms, fetching from DB: {}", missingIds.size(), missingIds);

            try {
                List<BaseDeliveryTerms> fromDb = deliveryTermsRepo.findByIds(companyId, missingIds)
                        .collect(Collectors.toList());

                result.addAll(fromDb);

                // Step 3: Cache the newly fetched delivery terms
                if (!fromDb.isEmpty()) {
                    putMultipleToCache(companyId, fromDb);
                    log.debug("Cached {} delivery terms from DB for company: {}", fromDb.size(), companyId);
                }
            } catch (Exception e) {
                log.error("Failed to fetch delivery terms from DB for company: {}, IDs: {}", companyId, missingIds, e);
            }
        }

        log.debug("Retrieved {} delivery terms for company {} (cache hits: {}, DB fetches: {})",
                result.size(), companyId, deliveryTermsIds.size() - missingIds.size(), missingIds.size());

        return result;
    }

    /**
     * Get single BaseDeliveryTerms by ID with fallback to database
     */
    public Optional<BaseDeliveryTerms> getDeliveryTermsById(Long companyId, Long deliveryTermsId) {
        List<BaseDeliveryTerms> deliveryTermsList = getDeliveryTermsByIds(companyId, Set.of(deliveryTermsId));
        return deliveryTermsList.stream().findFirst();
    }

    /**
     * Remove delivery terms from cache
     */
    public void evictFromCache(Long companyId, Long deliveryTermsId) {
        try {
            String cacheKey = generateCacheKey(companyId, deliveryTermsId);
            RMap<String, String> cache = redissonClient.getMap(DELIVERY_TERMS_CACHE_PREFIX);
            cache.remove(cacheKey);
            log.debug("Evicted delivery terms from cache: {}:{}", companyId, deliveryTermsId);
        } catch (Exception e) {
            log.warn("Failed to evict delivery terms from cache: {}:{}", companyId, deliveryTermsId, e);
        }
    }

    /**
     * Clear all delivery terms cache for a company
     */
    public void clearCompanyCache(Long companyId) {
        try {
            RMap<String, String> cache = redissonClient.getMap(DELIVERY_TERMS_CACHE_PREFIX);

            // Get all keys matching the pattern
            Set<String> keysToDelete = cache.keySet().stream()
                    .filter(key -> key.startsWith(DELIVERY_TERMS_CACHE_PREFIX + companyId + ":"))
                    .collect(Collectors.toSet());

            if (!keysToDelete.isEmpty()) {
                for (String key : keysToDelete) {
                    cache.removeAsync(key);
                }
                log.info("Cleared {} delivery terms cache entries for company: {}", keysToDelete.size(), companyId);
            }
        } catch (Exception e) {
            log.warn("Failed to clear delivery terms cache for company: {}", companyId, e);
        }
    }

    /**
     * Warm up cache by preloading delivery terms for a company
     */
    public void warmUpCache(Long companyId, Set<Long> deliveryTermsIds) {
        try {
            log.info("Warming up delivery terms cache for company: {} with {} delivery terms", companyId, deliveryTermsIds.size());

            List<BaseDeliveryTerms> deliveryTermsList = deliveryTermsRepo.findByIds(companyId, deliveryTermsIds)
                    .collect(Collectors.toList());

            if (!deliveryTermsList.isEmpty()) {
                putMultipleToCache(companyId, deliveryTermsList);
                log.info("Warmed up cache with {} delivery terms for company: {}", deliveryTermsList.size(), companyId);
            }
        } catch (Exception e) {
            log.error("Failed to warm up delivery terms cache for company: {}", companyId, e);
        }
    }

    /**
     * Get cache statistics for monitoring
     */
    public Map<String, Object> getCacheStats(Long companyId) {
        try {
            RMap<String, String> cache = redissonClient.getMap(DELIVERY_TERMS_CACHE_PREFIX);
            String prefix = DELIVERY_TERMS_CACHE_PREFIX + companyId + ":";

            long cacheEntries = cache.keySet().stream()
                    .filter(key -> key.startsWith(prefix))
                    .count();

            Map<String, Object> stats = new HashMap<>();
            stats.put("companyId", companyId);
            stats.put("cachedEntries", cacheEntries);
            stats.put("cachePrefix", prefix);
            stats.put("ttlHours", CACHE_TTL_HOURS);

            return stats;
        } catch (Exception e) {
            log.warn("Failed to get cache stats for company: {}", companyId, e);
            return Map.of("error", e.getMessage());
        }
    }
}
