package com.xdp.po.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xdp.po.dto.response.BasePurOrg;
import com.xdp.po.repository.PurOrgRepo;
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
public class PurOrgCacheService {

    private final RedissonClient redissonClient;
    private final PurOrgRepo purOrgRepo;
    private final ObjectMapper objectMapper;

    private static final String PURORG_CACHE_PREFIX = "purorg:";
    private static final long CACHE_TTL_HOURS = 24;

    public String generateCacheKey(Long companyId, Long purOrgId) {
        return PURORG_CACHE_PREFIX + companyId + ":" + purOrgId;
    }

    public String generateBulkCacheKey(Long companyId) {
        return PURORG_CACHE_PREFIX + "bulk:" + companyId;
    }

    public Optional<BasePurOrg> getFromCache(Long companyId, Long purOrgId) {
        try {
            String cacheKey = generateCacheKey(companyId, purOrgId);
            RMap<String, String> cache = redissonClient.getMap(PURORG_CACHE_PREFIX);
            String cachedValue = cache.get(cacheKey);
            
            if (cachedValue != null) {
                BasePurOrg purOrg = objectMapper.readValue(cachedValue, BasePurOrg.class);
                log.debug("Cache hit for purOrg: {}:{}", companyId, purOrgId);
                return Optional.of(purOrg);
            }
            
            log.debug("Cache miss for purOrg: {}:{}", companyId, purOrgId);
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Failed to get purOrg from cache: {}:{}", companyId, purOrgId, e);
            return Optional.empty();
        }
    }

    public void putToCache(Long companyId, BasePurOrg purOrg) {
        try {
            String cacheKey = generateCacheKey(companyId, purOrg.getId());
            String jsonValue = objectMapper.writeValueAsString(purOrg);
            
            RMap<String, String> cache = redissonClient.getMap(PURORG_CACHE_PREFIX);
            cache.put(cacheKey, jsonValue);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached purOrg: {}:{}", companyId, purOrg.getId());
        } catch (Exception e) {
            log.warn("Failed to put purOrg to cache: {}:{}", companyId, purOrg.getId(), e);
        }
    }

    public void putMultipleToCache(Long companyId, List<BasePurOrg> purOrgs) {
        try {
            RMap<String, String> cache = redissonClient.getMap(PURORG_CACHE_PREFIX);
            Map<String, String> cacheData = new HashMap<>();
            
            for (BasePurOrg purOrg : purOrgs) {
                String cacheKey = generateCacheKey(companyId, purOrg.getId());
                String jsonValue = objectMapper.writeValueAsString(purOrg);
                cacheData.put(cacheKey, jsonValue);
            }
            
            cache.putAll(cacheData);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached {} purOrgs for company: {}", purOrgs.size(), companyId);
        } catch (Exception e) {
            log.warn("Failed to put multiple purOrgs to cache for company: {}", companyId, e);
        }
    }

    public void removeFromCache(Long companyId, Long purOrgId) {
        try {
            String cacheKey = generateCacheKey(companyId, purOrgId);
            RMap<String, String> cache = redissonClient.getMap(PURORG_CACHE_PREFIX);
            cache.remove(cacheKey);
            
            log.debug("Removed purOrg from cache: {}:{}", companyId, purOrgId);
        } catch (Exception e) {
            log.warn("Failed to remove purOrg from cache: {}:{}", companyId, purOrgId, e);
        }
    }

    public void clearCompanyCache(Long companyId) {
        try {
            RMap<String, String> cache = redissonClient.getMap(PURORG_CACHE_PREFIX);
            Set<String> keysToRemove = cache.keySet().stream()
                    .filter(key -> key.startsWith(PURORG_CACHE_PREFIX + companyId + ":"))
                    .collect(Collectors.toSet());
            
            if (!keysToRemove.isEmpty()) {
                for (String key : keysToRemove) {
                    cache.remove(key);
                }
                log.debug("Cleared {} purOrg cache entries for company: {}", keysToRemove.size(), companyId);
            }
        } catch (Exception e) {
            log.warn("Failed to clear purOrg cache for company: {}", companyId, e);
        }
    }

    public List<BasePurOrg> getBulkFromCache(Long companyId) {
        try {
            String bulkKey = generateBulkCacheKey(companyId);
            RMap<String, String> cache = redissonClient.getMap(PURORG_CACHE_PREFIX);
            String cachedValue = cache.get(bulkKey);
            
            if (cachedValue != null) {
                List<BasePurOrg> purOrgs = objectMapper.readValue(cachedValue, 
                    objectMapper.getTypeFactory().constructCollectionType(List.class, BasePurOrg.class));
                log.debug("Cache hit for bulk purOrgs: {}", companyId);
                return purOrgs;
            }
            
            log.debug("Cache miss for bulk purOrgs: {}", companyId);
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Failed to get bulk purOrgs from cache: {}", companyId, e);
            return Collections.emptyList();
        }
    }

    public void putBulkToCache(Long companyId, List<BasePurOrg> purOrgs) {
        try {
            String bulkKey = generateBulkCacheKey(companyId);
            String jsonValue = objectMapper.writeValueAsString(purOrgs);
            
            RMap<String, String> cache = redissonClient.getMap(PURORG_CACHE_PREFIX);
            cache.put(bulkKey, jsonValue);
            cache.expireAsync(CACHE_TTL_HOURS, TimeUnit.HOURS);
            
            log.debug("Cached bulk purOrgs for company: {}", companyId);
        } catch (Exception e) {
            log.warn("Failed to put bulk purOrgs to cache for company: {}", companyId, e);
        }
    }
}
