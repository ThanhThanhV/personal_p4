package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.po.cache.DeliveryTermsCacheService;
import com.xdp.lib.dto.RequestContext;
import com.xdp.po.dto.DeliveryTermsDTO;
import com.xdp.po.dto.PurTypeDTO;
import com.xdp.po.dto.request.DeliveryTermsRequest;
import com.xdp.po.dto.response.BaseDeliveryTerms;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.model.DeliveryTerms;
import com.xdp.po.repository.DeliveryTermsRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Slf4j
public class DeliveryTermsService {

    @Autowired
    private DeliveryTermsRepo repo;

    @Autowired
    private DeliveryTermsCacheService cacheService;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, DeliveryTermsRequest request) {
        repo.findByCompanyIdAndTypeAndCode(context.getCompanyId(), request.getType(), request.getCode())
                .ifPresent(deliveryTerms -> {
                    throw new BusinessException(ApplicationConstants.ValidationCode.delivery_terms_type_code_exists);
                });
    }

    private void valid(DeliveryTermsRequest request) {
        if (StringUtils.isEmpty(request.getCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.delivery_terms_code_required);
        }
        /*if (StringUtils.isEmpty(request.getType())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.delivery_terms_type_required);
        }*/
    }

    @Transactional
    public DeliveryTerms create(RequestContext context, DeliveryTermsRequest request) {
        valid(request);
        checkExists(context, request);
        DeliveryTerms deliveryTerms = repo.save(DeliveryTerms.of(context, request));
        cacheService.putToCache(context.getCompanyId(), BaseDeliveryTerms.of(deliveryTerms));
        return deliveryTerms;
    }

    @Transactional
    public DeliveryTerms update(RequestContext context, Long id, DeliveryTermsRequest request) throws Exception {
        DeliveryTerms deliveryTerms = findById(context, id);
        valid(request);
        deliveryTerms.updateFrom(context, request);
        DeliveryTerms updatedDeliveryTerms = repo.save(deliveryTerms);
        cacheService.putToCache(context.getCompanyId(), BaseDeliveryTerms.of(updatedDeliveryTerms));
        return updatedDeliveryTerms;
    }

    @Transactional
    public DeliveryTerms disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public DeliveryTerms changeStatus(RequestContext context, Long id, Integer status) {
        DeliveryTerms deliveryTerms = findById(context, id);
        deliveryTerms.changeStatus(context, status);
        DeliveryTerms updatedDeliveryTerms = repo.save(deliveryTerms);
        cacheService.putToCache(context.getCompanyId(), BaseDeliveryTerms.of(updatedDeliveryTerms));
        return updatedDeliveryTerms;
    }

    @Transactional
    public DeliveryTerms enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public DeliveryTerms findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new BusinessException(ApplicationConstants.ValidationCode.delivery_terms_not_found));
    }

    @Transactional(readOnly = true)
    public Map<String, DeliveryTermsDTO> getMapByCodes(RequestContext context, Set<String> codes) {
        if (ObjectUtils.isEmpty(codes)) {
            return Map.of();
        }

        try (Stream<DeliveryTermsDTO> stream = repo.getByCodes(context.getCompanyId(), codes)) {
            return stream
                    .collect(Collectors.toMap(
                            DeliveryTermsDTO::getCode,
                            Function.identity(),
                            (u1, u2) -> u1
                    ));
        }
    }

    @Transactional(readOnly = true)
    public Page<DeliveryTerms> search(RequestContext context, BasicSearch searchRequest, Pageable pageable) {
        return repo.search(
                context.getCompanyId(), searchRequest.getKeyword(),
                searchRequest.getStatus(), searchRequest.getType(), pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<DeliveryTerms> searchByType(RequestContext context, String type, String keyword, Integer status, Pageable pageable) {
        return repo.searchByType(context.getCompanyId(), type, keyword, status, pageable);
    }

    @Transactional
    public List<DeliveryTerms> importList(RequestContext context, boolean forceUpdate, String type, List<DeliveryTermsRequest> requests) {
        return requests.stream().map(request -> {
            try {
                if (forceUpdate) {
                    // Try to find existing by code and type
                    repo.findByCompanyIdAndTypeAndCode(context.getCompanyId(), type, request.getCode())
                            .ifPresent(existing -> {
                                existing.updateFrom(context, request);
                                repo.save(existing);
                            });
                    return null; // Will be handled by the existing entity
                } else {
                    return create(context, request);
                }
            } catch (Exception e) {
                log.error("Error importing delivery terms: {}", e.getMessage());
                return null;
            }
        }).filter(Objects::nonNull).collect(Collectors.toList());
    }

    // =============== Cache Management Methods ===============

    @Transactional(readOnly = true)
    public List<BaseDeliveryTerms> getDeliveryTermsByIds(RequestContext context, Set<Long> deliveryTermsIds) {
        return cacheService.getDeliveryTermsByIds(context.getCompanyId(), deliveryTermsIds);
    }

    @Transactional(readOnly = true)
    public BaseDeliveryTerms getDeliveryTermsById(RequestContext context, Long id) {
        return cacheService.getDeliveryTermsById(context.getCompanyId(), id)
                .orElseThrow(() -> new BusinessException(ApplicationConstants.ValidationCode.delivery_terms_not_found));
    }

    @Transactional
    public void warmUpCache(RequestContext context, Set<Long> deliveryTermsIds) {
        cacheService.warmUpCache(context.getCompanyId(), deliveryTermsIds);
    }

    @Transactional
    public void clearCache(RequestContext context) {
        cacheService.clearCompanyCache(context.getCompanyId());
    }

    @Transactional(readOnly = true)
    public Object getCacheStats(RequestContext context) {
        return cacheService.getCacheStats(context.getCompanyId());
    }
}
