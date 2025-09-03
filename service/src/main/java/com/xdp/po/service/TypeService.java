package com.xdp.po.service;

import com.xdp.po.cache.TypeCacheService;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.TypeRequest;
import com.xdp.po.dto.response.BaseType;
import com.xdp.po.dto.search.BasicSearch;
import com.xdp.po.model.Type;
import com.xdp.po.repository.TypeRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Slf4j
public class TypeService {
    @Autowired
    private TypeRepo repo;

    @Autowired
    private TypeCacheService cacheService;

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, TypeRequest request) {
        repo.findByCompanyIdAndCode(context.getCompanyId(), request.getCode()).ifPresent(type -> {
            throw new BusinessException(ApplicationConstants.ValidationCode.type_code_exits);
        });
    }

    private void valid(TypeRequest request) {
        if (StringUtils.isEmpty(request.getCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.type_code_required);
        }
    }

    @Transactional
    public Type create(RequestContext context, TypeRequest request) {
        valid(request);
        checkExists(context, request);
        Type type = repo.save(Type.of(context, request));
        cacheService.putToCache(context.getCompanyId(), BaseType.of(type));
        return type;
    }

    @Transactional
    public Type update(RequestContext context, Long id, TypeRequest request) throws Exception {
        Type type = findById(context, id);
        valid(request);
        type.updateFrom(context, request);
        Type updatedType = repo.save(type);
        cacheService.putToCache(context.getCompanyId(), BaseType.of(updatedType));
        return updatedType;
    }

    @Transactional
    public Type disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public Type changeStatus(RequestContext context, Long id, Integer status) {
        Type type = findById(context, id);
        type.changeStatus(context, status);
        Type updatedType = repo.save(type);
        cacheService.putToCache(context.getCompanyId(), BaseType.of(updatedType));
        return updatedType;
    }

    @Transactional
    public Type enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public Type findById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(ApplicationConstants.ValidationCode.entity_not_found));
    }

    @Transactional(readOnly = true)
    public Page<Type> search(RequestContext context, BasicSearch search, Pageable pageable) {
        return repo.findByCompanyId(context.getCompanyId(), search.getKeyword(), search.getStatus(), pageable);
    }

    @Transactional(readOnly = true)
    public List<BaseType> findByIds(RequestContext context, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return repo.findByIds(context.getCompanyId(), ids).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<String> getCodes(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        return repo.getCode(context.getCompanyId(), codes);
    }

    @Transactional(readOnly = true)
    public List<Type> getByCodes(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        return repo.getTypeByCodes(context.getCompanyId(), codes).collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> importList(RequestContext requestContext, boolean forceUpdate, List<TypeRequest> typeRequests) throws Exception {
        Map<String, Object> result = new HashMap<>();
        List<Type> created = new ArrayList<>();
        List<Type> updated = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (TypeRequest request : typeRequests) {
            try {
                if (forceUpdate) {
                    // Try to find existing by code
                    Optional<Type> existing = repo.findByCompanyIdAndCode(requestContext.getCompanyId(), request.getCode());
                    if (existing.isPresent()) {
                        Type type = existing.get();
                        type.updateFrom(requestContext, request);
                        updated.add(repo.save(type));
                    } else {
                        created.add(repo.save(Type.of(requestContext, request)));
                    }
                } else {
                    created.add(repo.save(Type.of(requestContext, request)));
                }
            } catch (Exception e) {
                log.error("Error importing type: {}", request.getCode(), e);
                errors.add("Error importing " + request.getCode() + ": " + e.getMessage());
            }
        }

        // Update cache
        if (!created.isEmpty()) {
            List<BaseType> baseTypes = created.stream().map(BaseType::of).collect(Collectors.toList());
            cacheService.putMultipleToCache(requestContext.getCompanyId(), baseTypes);
        }
        if (!updated.isEmpty()) {
            List<BaseType> baseTypes = updated.stream().map(BaseType::of).collect(Collectors.toList());
            cacheService.putMultipleToCache(requestContext.getCompanyId(), baseTypes);
        }

        result.put("created", created.size());
        result.put("updated", updated.size());
        result.put("errors", errors);
        return result;
    }
}
