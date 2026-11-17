package com.xdp.po.integration;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.MapUtils;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.po.cache.DeliveryTermsCacheService;
import com.xdp.po.cache.PurTypeCacheService;
import com.xdp.scm_po.sdk.dto.response.BaseDeliveryTerms;
import com.xdp.scm_po.sdk.dto.response.BaseType;
import com.xdp.po.model.DeliveryTerms;
import com.xdp.po.model.PurType;
import com.xdp.po.repository.DeliveryTermsRepo;
import com.xdp.po.repository.PurTypeRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PurchasingCategorySyncService {

    private final PurTypeRepo purTypeRepo;

    private final DeliveryTermsRepo deliveryTermsRepo;

    private final PurTypeCacheService purTypeCache;

    private final DeliveryTermsCacheService deliveryTermsCache;

    @Transactional
    public void sync(Long companyId, CategoryDetailsDTO category) {
        if (companyId == null || companyId <= 0 || category.getId() == null || category.getId() <= 0
                || category.getCode() == null || category.getCode().isBlank()) {
            throw new IllegalArgumentException("Invalid purchasing Category identity");
        }
        RequestContext context = RequestContext.of(companyId, "md-service");
        if ("pur-type".equals(category.getType())) {
            syncPurType(context, category);
        } else if ("pur-delivery".equals(category.getType())) {
            syncDelivery(context, category);
        }
    }

    private void syncPurType(RequestContext context, CategoryDetailsDTO category) {
        PurType row = purTypeRepo.findByCompanyIdAndId(context.getCompanyId(), category.getId())
                .orElseGet(() -> new PurType());
        purTypeRepo.findByCompanyIdAndCode(context.getCompanyId(), category.getCode()).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), category.getId())) {
                throw new IllegalStateException("Conflicting PO purchase type ID for " + category.getCode());
            }
        });
        if (row.getId() != null && !Objects.equals(row.getCode(), category.getCode())) {
            throw new IllegalStateException("Conflicting PO purchase type code for " + category.getId());
        }
        Map<String, Object> before = business(row);
        if (row.getId() == null) {
            row.setId(category.getId());
            row.setCompanyId(context.getCompanyId());
            row.setCreateBy(context.getRequester());
            row.setCreateDate(context.getRequestTime());
        }
        row.setCode(category.getCode());
        row.setName(category.getName());
        row.setDescription(category.getDescription());
        row.setStatus(category.getStatus());
        row.setType(MdPurchasingCategoryFields.text(category, "type"));
        row.setDuration(MdPurchasingCategoryFields.duration(category));
        row.setTransType(MdPurchasingCategoryFields.text(category, "transType"));
        row.setItemType(MdPurchasingCategoryFields.text(category, "itemType"));
        if (before.equals(business(row))) return;
        row.setUpdateBy(context.getRequester());
        row.setModifiedDate(context.getRequestTime());
        purTypeCache.putToCache(context.getCompanyId(), BaseType.of(purTypeRepo.save(row)));
    }

    private void syncDelivery(RequestContext context, CategoryDetailsDTO category) {
        String type = MdPurchasingCategoryFields.text(category, "deliveryTermType");
        DeliveryTerms row = deliveryTermsRepo.findByCompanyIdAndId(context.getCompanyId(), category.getId())
                .orElseGet(DeliveryTerms::new);
        deliveryTermsRepo.findByCompanyIdAndTypeAndCode(context.getCompanyId(), type, category.getCode())
                .ifPresent(existing -> {
                    if (!Objects.equals(existing.getId(), category.getId())) {
                        throw new IllegalStateException("Conflicting PO delivery ID for " + category.getCode());
                    }
                });
        if (row.getId() != null && !Objects.equals(row.getCode(), category.getCode())) {
            throw new IllegalStateException("Conflicting PO delivery code for " + category.getId());
        }
        Map<String, Object> before = business(row);
        if (row.getId() == null) {
            row.setId(category.getId());
            row.setCompanyId(context.getCompanyId());
            row.setCreateBy(context.getRequester());
            row.setCreateDate(context.getRequestTime());
        }
        row.setCode(category.getCode());
        row.setType(type);
        row.setName(category.getName());
        row.setDescription(category.getDescription());
        row.setLocale(category.getLocale());
        row.setStatus(category.getStatus());
        if (before.equals(business(row))) return;
        row.setUpdateBy(context.getRequester());
        row.setModifiedDate(context.getRequestTime());
        deliveryTermsCache.putToCache(context.getCompanyId(), BaseDeliveryTerms.of(deliveryTermsRepo.save(row)));
    }

    private static Map<String, Object> business(Object row) {
        Map<String, Object> result = new HashMap<>(MapUtils.toMap(row));
        result.keySet().removeAll(Set.of("version", "createBy", "createDate", "updateBy", "modifiedDate"));
        return result;
    }
}
