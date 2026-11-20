package com.xdp.po.service;

import com.xdp.po.utils.ValidateUtils;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.po.cache.DeliveryTermsCacheService;
import com.xdp.lib.dto.RequestContext;
import com.xdp.scm_po.sdk.dto.DeliveryTermsDTO;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;
import com.xdp.scm_po.sdk.dto.request.DeliveryTermsRequest;
import com.xdp.scm_po.sdk.dto.response.BaseDeliveryTerms;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.integration.PurchasingCategoryPublisher;
import com.xdp.po.integration.MdPurchasingCategoryFields;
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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Slf4j
@Deprecated(forRemoval = true)
public class DeliveryTermsService {

    @Autowired
    private DeliveryTermsRepo repo;

    @Autowired
    private DeliveryTermsCacheService cacheService;

    @Autowired
    private PurchasingCategoryPublisher categoryPublisher;

    @Autowired(required = false)
    private MdPoCatalog mdPoCatalog;

    /**
     * Tra cứu danh mục điều kiện giao hàng từ Category chung của MD (type = 'pur-delivery').
     */
    public Map<String, CategoryDetailsDTO> findFromMdByCodes(RequestContext context, Set<String> codes) {
        if (mdPoCatalog == null || codes == null || codes.isEmpty()) return Map.of();
        return mdPoCatalog.purDeliveriesByCodes(context, codes);
    }

    /**
     * Tra cứu danh mục điều kiện giao hàng theo ID từ Category chung của MD (type = 'pur-delivery').
     */
    public Map<Long, CategoryDetailsDTO> findFromMdByIds(RequestContext context, Set<Long> ids) {
        if (mdPoCatalog == null || ids == null || ids.isEmpty()) return Map.of();
        return mdPoCatalog.purDeliveriesByIds(context, ids);
    }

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
        ValidateUtils.validateCode(request.getCode());
        valid(request);
        checkExists(context, request);
        DeliveryTerms deliveryTerms = repo.save(DeliveryTerms.of(context, request));
        cacheService.putToCache(context.getCompanyId(), BaseDeliveryTerms.of(deliveryTerms));
        categoryPublisher.publish(context, deliveryTerms);
        return deliveryTerms;
    }

    @Transactional
    public DeliveryTerms update(RequestContext context, Long id, DeliveryTermsRequest request) throws Exception {
        DeliveryTerms deliveryTerms = findLocalById(context, id);
        valid(request);
        ValidateUtils.validateCode(request.getCode(), deliveryTerms.getCode());
        deliveryTerms.updateFrom(context, request);
        DeliveryTerms updatedDeliveryTerms = repo.save(deliveryTerms);
        cacheService.putToCache(context.getCompanyId(), BaseDeliveryTerms.of(updatedDeliveryTerms));
        categoryPublisher.publish(context, updatedDeliveryTerms);
        return updatedDeliveryTerms;
    }

    @Transactional
    public DeliveryTerms disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public DeliveryTerms changeStatus(RequestContext context, Long id, Integer status) {
        DeliveryTerms deliveryTerms = findLocalById(context, id);
        deliveryTerms.changeStatus(context, status);
        DeliveryTerms updatedDeliveryTerms = repo.save(deliveryTerms);
        cacheService.putToCache(context.getCompanyId(), BaseDeliveryTerms.of(updatedDeliveryTerms));
        categoryPublisher.publish(context, updatedDeliveryTerms);
        return updatedDeliveryTerms;
    }

    @Transactional
    public DeliveryTerms enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public DeliveryTerms findById(RequestContext context, Long id) {
        if (mdPoCatalog != null && id != null) {
            Map<Long, CategoryDetailsDTO> map = mdPoCatalog.purDeliveriesByIds(context, Set.of(id));
            if (map != null && map.containsKey(id) && map.get(id) != null) {
                CategoryDetailsDTO cat = map.get(id);
                DeliveryTerms dt = new DeliveryTerms();
                dt.setId(cat.getId());
                dt.setCompanyId(context.getCompanyId());
                dt.setCode(cat.getCode());
                dt.setName(cat.getName());
                dt.setType(MdPurchasingCategoryFields.text(cat, "deliveryTermType"));
                dt.setDescription(cat.getDescription());
                dt.setStatus(cat.getStatus());
                return dt;
            }
        }
        return findLocalById(context, id);
    }

    // V1 writes its own managed row; a DTO mapped from MD is never saved to the old table.
    private DeliveryTerms findLocalById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new BusinessException(ApplicationConstants.ValidationCode.delivery_terms_not_found));
    }

    @Transactional(readOnly = true)
    public Map<String, DeliveryTermsDTO> getMapByCodes(RequestContext context, Set<String> codes) {
        if (ObjectUtils.isEmpty(codes)) {
            return Map.of();
        }
        if (mdPoCatalog != null) {
            Map<String, CategoryDetailsDTO> mdMap = mdPoCatalog.purDeliveriesByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                Map<String, DeliveryTermsDTO> result = new HashMap<>();
                mdMap.forEach((k, v) -> {
                    if (v != null) {
                        result.put(k, DeliveryTermsDTO.builder()
                                .id(v.getId())
                                .code(v.getCode())
                                .name(v.getName())
                                .type(MdPurchasingCategoryFields.text(v, "deliveryTermType"))
                                .description(v.getDescription())
                                .status(v.getStatus())
                                .build());
                    }
                });
                if (result.size() == codes.size()) return result;
            }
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
        Set<String> codes = requests.stream().filter(Objects::nonNull).map(DeliveryTermsRequest::getCode)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, DeliveryTerms> existingByCode = repo.findByCompanyIdAndTypeAndCodeIn(context.getCompanyId(), type, codes)
                .stream().collect(Collectors.toMap(DeliveryTerms::getCode, Function.identity()));
        List<DeliveryTerms> writes = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (DeliveryTermsRequest request : requests) {
            if (request == null) throw new IllegalArgumentException("Import row is required");
            request.setType(type);
            valid(request);
            if (!seen.add(request.getCode())) throw new IllegalArgumentException("Duplicate import code");
            DeliveryTerms row = existingByCode.get(request.getCode());
            ValidateUtils.validateCode(request.getCode(),
                    forceUpdate && row != null ? row.getCode() : null);
            if (row == null) {
                row = DeliveryTerms.of(context, type, request);
            } else {
                if (!forceUpdate) throw new IllegalArgumentException("Delivery code already exists");
                row.updateFrom(context, request);
            }
            writes.add(row);
        }
        List<DeliveryTerms> saved = repo.saveAll(writes);
        saved.forEach(row -> categoryPublisher.publish(context, row));
        cacheService.clearCompanyCache(context.getCompanyId());
        return saved;
    }

    // =============== Cache Management Methods ===============

    @Transactional(readOnly = true)
    public List<BaseDeliveryTerms> getDeliveryTermsByIds(RequestContext context, Set<Long> deliveryTermsIds) {
        if (mdPoCatalog != null && deliveryTermsIds != null && !deliveryTermsIds.isEmpty()) {
            Map<Long, CategoryDetailsDTO> mdMap = mdPoCatalog.purDeliveriesByIds(context, deliveryTermsIds);
            if (mdMap != null && !mdMap.isEmpty()) {
                return mdMap.values().stream()
                        .filter(Objects::nonNull)
                        .map(c -> BaseDeliveryTerms.builder()
                                .id(c.getId())
                                .code(c.getCode())
                                .name(c.getName())
                                .type(MdPurchasingCategoryFields.text(c, "deliveryTermType"))
                                .status(c.getStatus())
                                .build())
                        .collect(Collectors.toList());
            }
        }
        return cacheService.getDeliveryTermsByIds(context.getCompanyId(), deliveryTermsIds);
    }

    @Transactional(readOnly = true)
    public BaseDeliveryTerms getDeliveryTermsById(RequestContext context, Long id) {
        if (mdPoCatalog != null && id != null) {
            Map<Long, CategoryDetailsDTO> mdMap = mdPoCatalog.purDeliveriesByIds(context, Set.of(id));
            if (mdMap != null && mdMap.containsKey(id) && mdMap.get(id) != null) {
                CategoryDetailsDTO c = mdMap.get(id);
                return BaseDeliveryTerms.builder()
                        .id(c.getId())
                        .code(c.getCode())
                        .name(c.getName())
                        .type(MdPurchasingCategoryFields.text(c, "deliveryTermType"))
                        .status(c.getStatus())
                        .build();
            }
        }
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
