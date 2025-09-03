package com.xdp.po.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.dto.response.BasePurGroup;
import com.xdp.po.repository.PurGroupRepo;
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
public class PurGroupCacheService {

    private final RedissonClient redissonClient;
    private final PurGroupRepo purGroupRepo;
    private final ObjectMapper objectMapper;

    private static final String PURGROUP_CACHE_PREFIX = "purgroup:";
    private static final long CACHE_TTL_HOURS = 24;

    public String generateCacheKey(Long companyId, Long purGroupId) {
        return PURGROUP_CACHE_PREFIX + companyId + ":" + purGroupId;
    }

    public String generateBulkCacheKey(Long companyId) {
        return PURGROUP_CACHE_PREFIX + "bulk:" + companyId;
    }

    public Optional<BasePurGroup> getFromCache(Long companyId, Long purGroupId) {
        try {
            String cacheKey = generateCacheKey(companyId, purGroupId);
            RMap<String, String> cache = redissonClient.getMap(PURGROUP_CACHE_PREFIX);
            String cachedValue = cache.get(cacheKey);
            
            if (cachedValue != null) {
                BasePurGroup purGroup = objectMapper.readValue(cachedValue, BasePurGroup.class);
                log.debug("Cache hit for purGroup: {}:{}", companyId, purGroupId);
                return Optional.of(purGroup);
            }
            
            log.debug("Cache miss for purGroup: {}:{}", companyId, purGroupId);
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Failed to get purGroup from cache: {}:{}", companyId, purGroupId, e);
            return Optional.empty();
        }
    }

    public void putToCache(Long companyId, BasePurGroup purGroup) {
        try {
            String cacheKey = generateCacheKey(companyId, purGroup.getId());
            String jsonValue = objectMapper.writeValueAsString(purGroup);
            
            RMap<String, String> cache = redissonClient.getMap(PURGROUP_CACHE_PREFIX);
            cache.put(cacheKey, jsonValue);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached purGroup: {}:{}", companyId, purGroup.getId());
        } catch (Exception e) {
            log.warn("Failed to put purGroup to cache: {}:{}", companyId, purGroup.getId(), e);
        }
    }

    public void putMultipleToCache(Long companyId, List<BasePurGroup> purGroups) {
        try {
            RMap<String, String> cache = redissonClient.getMap(PURGROUP_CACHE_PREFIX);
            Map<String, String> cacheData = new HashMap<>();
            
            for (BasePurGroup purGroup : purGroups) {
                String cacheKey = generateCacheKey(companyId, purGroup.getId());
                String jsonValue = objectMapper.writeValueAsString(purGroup);
                cacheData.put(cacheKey, jsonValue);
            }
            
            cache.putAll(cacheData);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached {} purGroups for company: {}", purGroups.size(), companyId);
        } catch (Exception e) {
            log.warn("Failed to put multiple purGroups to cache for company: {}", companyId, e);
        }
    }

    public void removeFromCache(Long companyId, Long purGroupId) {
        try {
            String cacheKey = generateCacheKey(companyId, purGroupId);
            RMap<String, String> cache = redissonClient.getMap(PURGROUP_CACHE_PREFIX);
            cache.remove(cacheKey);
            
            log.debug("Removed purGroup from cache: {}:{}", companyId, purGroupId);
        } catch (Exception e) {
            log.warn("Failed to remove purGroup from cache: {}:{}", companyId, purGroupId, e);
        }
    }

    public void clearCompanyCache(Long companyId) {
        try {
            RMap<String, String> cache = redissonClient.getMap(PURGROUP_CACHE_PREFIX);
            Set<String> keysToRemove = cache.keySet().stream()
                    .filter(key -> key.startsWith(PURGROUP_CACHE_PREFIX + companyId + ":"))
                    .collect(Collectors.toSet());
            
            if (!keysToRemove.isEmpty()) {
                for (String key : keysToRemove) {
                    cache.remove(key);
                }
                log.debug("Cleared {} purGroup cache entries for company: {}", keysToRemove.size(), companyId);
            }
        } catch (Exception e) {
            log.warn("Failed to clear purGroup cache for company: {}", companyId, e);
        }
    }

    public List<BasePurGroup> getBulkFromCache(Long companyId) {
        try {
            String bulkKey = generateBulkCacheKey(companyId);
            RMap<String, String> cache = redissonClient.getMap(PURGROUP_CACHE_PREFIX);
            String cachedValue = cache.get(bulkKey);
            
            if (cachedValue != null) {
                List<BasePurGroup> purGroups = objectMapper.readValue(cachedValue, 
                    objectMapper.getTypeFactory().constructCollectionType(List.class, BasePurGroup.class));
                log.debug("Cache hit for bulk purGroups: {}", companyId);
                return purGroups;
            }
            
            log.debug("Cache miss for bulk purGroups: {}", companyId);
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Failed to get bulk purGroups from cache: {}", companyId, e);
            return Collections.emptyList();
        }
    }

    public void putBulkToCache(Long companyId, List<BasePurGroup> purGroups) {
        try {
            String bulkKey = generateBulkCacheKey(companyId);
            String jsonValue = objectMapper.writeValueAsString(purGroups);
            
            RMap<String, String> cache = redissonClient.getMap(PURGROUP_CACHE_PREFIX);
            cache.put(bulkKey, jsonValue);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached bulk purGroups for company: {}", companyId);
        } catch (Exception e) {
            log.warn("Failed to put bulk purGroups to cache for company: {}", companyId, e);
        }
    }
}
