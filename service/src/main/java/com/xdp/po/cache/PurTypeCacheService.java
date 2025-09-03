package com.xdp.po.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.dto.response.BaseType;
import com.xdp.po.repository.PurTypeRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RMap;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PurTypeCacheService {

    private final RedissonClient redissonClient;
    private final PurTypeRepo typeRepo;
    private final ObjectMapper objectMapper;

    private static final String TYPE_CACHE_PREFIX = "type:";
    private static final long CACHE_TTL_HOURS = 24;

    public String generateCacheKey(Long companyId, Long typeId) {
        return TYPE_CACHE_PREFIX + companyId + ":" + typeId;
    }

    public String generateBulkCacheKey(Long companyId) {
        return TYPE_CACHE_PREFIX + "bulk:" + companyId;
    }

    public Optional<BaseType> getFromCache(Long companyId, Long typeId) {
        try {
            String cacheKey = generateCacheKey(companyId, typeId);
            RMap<String, String> cache = redissonClient.getMap(TYPE_CACHE_PREFIX);
            String cachedValue = cache.get(cacheKey);
            
            if (cachedValue != null) {
                BaseType type = objectMapper.readValue(cachedValue, BaseType.class);
                log.debug("Cache hit for type: {}:{}", companyId, typeId);
                return Optional.of(type);
            }
            
            log.debug("Cache miss for type: {}:{}", companyId, typeId);
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Failed to get type from cache: {}:{}", companyId, typeId, e);
            return Optional.empty();
        }
    }

    public void putToCache(Long companyId, BaseType type) {
        try {
            String cacheKey = generateCacheKey(companyId, type.getId());
            String jsonValue = objectMapper.writeValueAsString(type);
            
            RMap<String, String> cache = redissonClient.getMap(TYPE_CACHE_PREFIX);
            cache.put(cacheKey, jsonValue);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached type: {}:{}", companyId, type.getId());
        } catch (Exception e) {
            log.warn("Failed to put type to cache: {}:{}", companyId, type.getId(), e);
        }
    }

    public void putMultipleToCache(Long companyId, List<BaseType> types) {
        try {
            RMap<String, String> cache = redissonClient.getMap(TYPE_CACHE_PREFIX);
            Map<String, String> cacheData = new HashMap<>();
            
            for (BaseType type : types) {
                String cacheKey = generateCacheKey(companyId, type.getId());
                String jsonValue = objectMapper.writeValueAsString(type);
                cacheData.put(cacheKey, jsonValue);
            }
            
            cache.putAll(cacheData);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached {} types for company: {}", types.size(), companyId);
        } catch (Exception e) {
            log.warn("Failed to put multiple types to cache for company: {}", companyId, e);
        }
    }

    public void removeFromCache(Long companyId, Long typeId) {
        try {
            String cacheKey = generateCacheKey(companyId, typeId);
            RMap<String, String> cache = redissonClient.getMap(TYPE_CACHE_PREFIX);
            cache.remove(cacheKey);
            
            log.debug("Removed type from cache: {}:{}", companyId, typeId);
        } catch (Exception e) {
            log.warn("Failed to remove type from cache: {}:{}", companyId, typeId, e);
        }
    }

    public void clearCompanyCache(Long companyId) {
        try {
            RMap<String, String> cache = redissonClient.getMap(TYPE_CACHE_PREFIX);
            Set<String> keysToRemove = cache.keySet().stream()
                    .filter(key -> key.startsWith(TYPE_CACHE_PREFIX + companyId + ":"))
                    .collect(Collectors.toSet());
            
            if (!keysToRemove.isEmpty()) {
                for (String key : keysToRemove) {
                    cache.remove(key);
                }
                log.debug("Cleared {} type cache entries for company: {}", keysToRemove.size(), companyId);
            }
        } catch (Exception e) {
            log.warn("Failed to clear type cache for company: {}", companyId, e);
        }
    }

    public List<BaseType> getBulkFromCache(Long companyId) {
        try {
            String bulkKey = generateBulkCacheKey(companyId);
            RMap<String, String> cache = redissonClient.getMap(TYPE_CACHE_PREFIX);
            String cachedValue = cache.get(bulkKey);
            
            if (cachedValue != null) {
                List<BaseType> types = objectMapper.readValue(cachedValue, 
                    objectMapper.getTypeFactory().constructCollectionType(List.class, BaseType.class));
                log.debug("Cache hit for bulk types: {}", companyId);
                return types;
            }
            
            log.debug("Cache miss for bulk types: {}", companyId);
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Failed to get bulk types from cache: {}", companyId, e);
            return Collections.emptyList();
        }
    }

    public void putBulkToCache(Long companyId, List<BaseType> types) {
        try {
            String bulkKey = generateBulkCacheKey(companyId);
            String jsonValue = objectMapper.writeValueAsString(types);
            
            RMap<String, String> cache = redissonClient.getMap(TYPE_CACHE_PREFIX);
            cache.put(bulkKey, jsonValue);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached bulk types for company: {}", companyId);
        } catch (Exception e) {
            log.warn("Failed to put bulk types to cache for company: {}", companyId, e);
        }
    }
}
