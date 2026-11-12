package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.request.PurGroupRequest;
import com.xdp.scm_po.sdk.dto.request.PurOrgRequest;
import com.xdp.po.model.EntityMapping;
import com.xdp.po.repository.EntityMappingsRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class EntityMappingsService {

    private final EntityMappingsRepo repo;


    @Transactional
    public void updateBatch(RequestContext context, PurGroupRequest request) {
        deleteBySource(context, request.getId(), ApplicationConstants.Mapping.PUR_ORG.name(), ApplicationConstants.Mapping.ORG.name());
        List<EntityMapping> results;
        if (ObjectUtils.isNotEmpty(request.getOrgs())) {
            results = repo.saveAll(EntityMapping.of(context, request));
            log.info("Created {} entity mappings", results.size());
        }
    }

    @Transactional
    public void updateBatch(RequestContext context, PurOrgRequest request) {
        deleteBySource(context, request.getId(), ApplicationConstants.Mapping.PUR_ORG.name(), ApplicationConstants.Mapping.ORG.name());
        List<EntityMapping> results;
        if (!request.getOrgs().isEmpty()) {
            results = repo.saveAll(EntityMapping.of(context, request));
            log.info("Created {} entity mappings", results.size());
        }
    }


    /**
     * Tạo nhiều mapping cùng lúc
     */
    @Transactional
    public void createBatch(RequestContext context, List<EntityMapping> requests) {
        List<EntityMapping> results = new ArrayList<>();
        if (!requests.isEmpty()) {
            results = repo.saveAll(results);
            log.info("Created {} entity mappings", results.size());
        }
    }

    /**
     * Xóa mapping theo source
     */
    @Transactional
    public void deleteBySource(RequestContext context, Long sourceId, String sourceType, String targetType) {
        repo.deleteBySource(context.getCompanyId(), sourceId, sourceType, targetType);
        log.info("Deleted entity mappings for source: {}:{}", sourceType, sourceId);
    }
}

