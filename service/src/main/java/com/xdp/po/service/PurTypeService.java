package com.xdp.po.service;

import com.xdp.po.utils.ValidateUtils;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.md.sdk.dto.CategoryDetailsDTO;
import com.xdp.po.cache.PurTypeCacheService;
import com.xdp.scm_po.sdk.dto.PurTypeDTO;
import com.xdp.po.dto.projection.SelectInfo;
import com.xdp.scm_po.sdk.dto.response.BaseType;
import com.xdp.scm_po.sdk.dto.search.BasicSearch;
import com.xdp.po.integration.MdPoCatalog;
import com.xdp.po.integration.PurchasingCategoryPublisher;
import com.xdp.po.integration.MdPurchasingCategoryFields;
import com.xdp.po.model.PurType;
import com.xdp.po.repository.PurTypeRepo;
import com.xdp.po.utils.ApplicationConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Slf4j
@Deprecated(forRemoval = true)
public class PurTypeService {

    @Autowired
    private PurTypeRepo repo;

    @Autowired
    private PurTypeCacheService cacheService;

    @Autowired
    private PurchasingCategoryPublisher categoryPublisher;

    @Autowired(required = false)
    private MdPoCatalog mdPoCatalog;

    /**
     * Tra cứu danh mục loại mua hàng từ Category chung của MD (type = 'pur-type').
     */
    public Map<String, CategoryDetailsDTO> findFromMdByCodes(RequestContext context, Set<String> codes) {
        if (mdPoCatalog == null || codes == null || codes.isEmpty())
            return Map.of();
        return mdPoCatalog.purTypesByCodes(context, codes);
    }

    /**
     * Tra cứu danh mục loại mua hàng theo ID từ Category chung của MD (type =
     * 'pur-type').
     */
    public Map<Long, CategoryDetailsDTO> findFromMdByIds(RequestContext context, Set<Long> ids) {
        if (mdPoCatalog == null || ids == null || ids.isEmpty())
            return Map.of();
        return mdPoCatalog.purTypesByIds(context, ids);
    }

    @Transactional(readOnly = true)
    public void checkExists(RequestContext context, PurTypeDTO dto) {
        repo.findByCompanyIdAndCode(context.getCompanyId(), dto.getCode()).ifPresent(type -> {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_type_exists_code);
        });
    }

    private void validate(PurTypeDTO dto) {
        if (StringUtils.isEmpty(dto.getCode())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_type_not_blank_code);
        }
        if (StringUtils.isEmpty(dto.getName())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.pur_type_not_blank_name);
        }
        /*
         * if (StringUtils.isEmpty(dto.getType())) {
         * throw new
         * BusinessException(ApplicationConstants.ValidationCode.pur_type_not_blank_type
         * );
         * }
         */
        // if (Stream.of(ApplicationConstants.PurchaseType.values()).noneMatch(t ->
        // t.getValue().equals(dto.getType()))) {
        // throw new
        // BusinessException(ApplicationConstants.ValidationCode.pur_type_not_found_type);
        // }
    }

    @Transactional
    public PurType create(RequestContext context, PurTypeDTO dto) {
        ValidateUtils.validateCode(dto.getCode());
        validate(dto);
        checkExists(context, dto);
        PurType type = repo.save(PurType.of(context, dto));
        cacheService.putToCache(context.getCompanyId(), BaseType.of(type));
        categoryPublisher.publish(context, type);
        return type;
    }

    @Transactional
    public PurType update(RequestContext context, Long id, PurTypeDTO dto) throws Exception {
        PurType type = findLocalById(context, id);
        validate(dto);
        ValidateUtils.validateCode(dto.getCode(), type.getCode());
        type.update(context, dto);
        PurType updatedType = repo.save(type);
        cacheService.putToCache(context.getCompanyId(), BaseType.of(updatedType));
        categoryPublisher.publish(context, updatedType);
        return updatedType;
    }

    @Transactional
    public PurType disable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_INACTIVE);
    }

    @Transactional
    public PurType changeStatus(RequestContext context, Long id, Integer status) {
        PurType type = findLocalById(context, id);
        type.changeStatus(context, status);
        PurType updatedType = repo.save(type);
        cacheService.putToCache(context.getCompanyId(), BaseType.of(updatedType));
        categoryPublisher.publish(context, updatedType);
        return updatedType;
    }

    @Transactional
    public PurType enable(RequestContext context, Long id) {
        return changeStatus(context, id, ApplicationConstants.ENTITY_ACTIVE);
    }

    @Transactional(readOnly = true)
    public PurType findById(RequestContext context, Long id) {
        if (mdPoCatalog != null && id != null) {
            Map<Long, CategoryDetailsDTO> map = mdPoCatalog.purTypesByIds(context, Set.of(id));
            if (map != null && map.containsKey(id) && map.get(id) != null) {
                CategoryDetailsDTO cat = map.get(id);
                PurType pt = new PurType();
                pt.setId(cat.getId());
                pt.setCompanyId(context.getCompanyId());
                pt.setCode(cat.getCode());
                pt.setName(cat.getName());
                pt.setDescription(cat.getDescription());
                pt.setType(MdPurchasingCategoryFields.text(cat, "type"));
                pt.setDuration(MdPurchasingCategoryFields.duration(cat));
                pt.setTransType(MdPurchasingCategoryFields.text(cat, "transType"));
                pt.setItemType(MdPurchasingCategoryFields.text(cat, "itemType"));
                pt.setStatus(cat.getStatus());
                return pt;
            }
        }
        return findLocalById(context, id);
    }

    // V1 writes its own managed row; a DTO mapped from MD is never saved to the old table.
    private PurType findLocalById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(ApplicationConstants.ValidationCode.entity_not_found));
    }

    @Transactional(readOnly = true)
    public PurType findByCode(RequestContext context, String code) {
        if (mdPoCatalog != null && code != null) {
            Map<String, CategoryDetailsDTO> map = mdPoCatalog.purTypesByCodes(context, Set.of(code));
            if (map != null && map.containsKey(code) && map.get(code) != null) {
                CategoryDetailsDTO cat = map.get(code);
                PurType pt = new PurType();
                pt.setId(cat.getId());
                pt.setCompanyId(context.getCompanyId());
                pt.setCode(cat.getCode());
                pt.setName(cat.getName());
                pt.setDescription(cat.getDescription());
                pt.setType(MdPurchasingCategoryFields.text(cat, "type"));
                pt.setDuration(MdPurchasingCategoryFields.duration(cat));
                pt.setTransType(MdPurchasingCategoryFields.text(cat, "transType"));
                pt.setItemType(MdPurchasingCategoryFields.text(cat, "itemType"));
                pt.setStatus(cat.getStatus());
                return pt;
            }
        }
        return repo.findByCompanyIdAndCode(context.getCompanyId(), code)
                .orElseThrow(() -> new EntityNotFoundException(ApplicationConstants.ValidationCode.entity_not_found));
    }

    @Transactional(readOnly = true)
    public Page<PurType> search(RequestContext context, BasicSearch search, Pageable pageable) {
        return repo.search(context.getCompanyId(), search.getKeyword(), search.getStatus(), pageable);
    }

    /**
     * Tìm kiếm loại mua phân trang theo mảng mã loại mua codes hoặc mảng IDs.
     */
    @Transactional(readOnly = true)
    public List<PurType> searchByCodesOrIds(RequestContext context, BasicSearch request) {
        Set<String> validCodes = Collections.emptySet();
        if (request != null && ObjectUtils.isNotEmpty(request.getCodes())) {
            validCodes = request.getCodes().stream()
                    .filter(c -> StringUtils.isNotBlank(c) && !"#".equals(c.trim()))
                    .map(String::trim)
                    .collect(Collectors.toSet());
        }

        Set<Long> validIds = Collections.emptySet();
        if (request != null && ObjectUtils.isNotEmpty(request.getIds())) {
            validIds = request.getIds().stream()
                    .filter(id -> id != null && id > 0)
                    .collect(Collectors.toSet());
        }

        Set<String> codes = validCodes.isEmpty() ? Set.of("#") : validCodes;
        Set<Long> ids = validIds.isEmpty() ? Set.of(-1L) : validIds;

        Integer status = (request != null && request.getStatus() != null && request.getStatus() != -1)
                ? request.getStatus()
                : 1;

        return repo.searchByCodesOrIds(context.getCompanyId(), codes, ids, status);
    }

    @Transactional(readOnly = true)
    public List<SelectInfo> getListBySelect(RequestContext context, BasicSearch search) {
        try (Stream<SelectInfo> stream = repo.getListBySelect(context.getCompanyId(),
                ApplicationConstants.ENTITY_ACTIVE)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public Map<Long, PurTypeDTO> getMapByIds(RequestContext context, Set<Long> ids) {
        if (ObjectUtils.isEmpty(ids)) {
            return Map.of();
        }
        if (mdPoCatalog != null) {
            Map<Long, CategoryDetailsDTO> mdMap = mdPoCatalog.purTypesByIds(context, ids);
            if (mdMap != null && !mdMap.isEmpty()) {
                Map<Long, PurTypeDTO> result = new HashMap<>();
                mdMap.forEach((k, v) -> {
                    if (v != null) {
                        result.put(k, PurTypeDTO.builder()
                                .id(v.getId())
                                .code(v.getCode())
                                .name(v.getName())
                                .description(v.getDescription())
                                .type(MdPurchasingCategoryFields.text(v, "type"))
                                .duration(MdPurchasingCategoryFields.duration(v))
                                .transType(MdPurchasingCategoryFields.text(v, "transType"))
                                .itemType(MdPurchasingCategoryFields.text(v, "itemType"))
                                .status(v.getStatus())
                                .build());
                    }
                });
                if (result.size() == ids.size()) return result;
            }
        }
        try (Stream<PurTypeDTO> stream = repo.getByIds(context.getCompanyId(), ids)) {
            return stream
                    .collect(Collectors.toMap(
                            PurTypeDTO::getId,
                            Function.identity(),
                            (u1, u2) -> u1));
        }
    }

    @Transactional(readOnly = true)
    public Map<String, PurTypeDTO> getMapByCodes(RequestContext context, Set<String> codes) {
        if (ObjectUtils.isEmpty(codes)) {
            return Map.of();
        }
        if (mdPoCatalog != null) {
            Map<String, CategoryDetailsDTO> mdMap = mdPoCatalog.purTypesByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                Map<String, PurTypeDTO> result = new HashMap<>();
                mdMap.forEach((k, v) -> {
                    if (v != null) {
                        result.put(k, PurTypeDTO.builder()
                                .id(v.getId())
                                .code(v.getCode())
                                .name(v.getName())
                                .description(v.getDescription())
                                .type(MdPurchasingCategoryFields.text(v, "type"))
                                .duration(MdPurchasingCategoryFields.duration(v))
                                .transType(MdPurchasingCategoryFields.text(v, "transType"))
                                .itemType(MdPurchasingCategoryFields.text(v, "itemType"))
                                .status(v.getStatus())
                                .build());
                    }
                });
                if (result.size() == codes.size()) return result;
            }
        }
        try (Stream<PurTypeDTO> stream = repo.getByCodes(context.getCompanyId(), codes)) {
            return stream
                    .collect(Collectors.toMap(
                            PurTypeDTO::getCode,
                            Function.identity(),
                            (u1, u2) -> u1));
        }
    }

    @Transactional(readOnly = true)
    public List<BaseType> findByIds(RequestContext context, Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        if (mdPoCatalog != null) {
            Map<Long, CategoryDetailsDTO> mdMap = mdPoCatalog.purTypesByIds(context, ids);
            if (mdMap != null && !mdMap.isEmpty()) {
                return mdMap.values().stream()
                        .filter(Objects::nonNull)
                        .map(c -> BaseType.builder()
                                .id(c.getId())
                                .code(c.getCode())
                                .name(c.getName())
                                .status(c.getStatus())
                                .build())
                        .collect(Collectors.toList());
            }
        }
        try (Stream<BaseType> stream = repo.findByIds(context.getCompanyId(), ids)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public List<String> getCodes(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        if (mdPoCatalog != null) {
            Map<String, CategoryDetailsDTO> mdMap = mdPoCatalog.purTypesByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                return new ArrayList<>(mdMap.keySet());
            }
        }
        return repo.getCode(context.getCompanyId(), codes);
    }

    @Transactional(readOnly = true)
    public List<PurType> getByCodes(RequestContext context, Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        if (mdPoCatalog != null) {
            Map<String, CategoryDetailsDTO> mdMap = mdPoCatalog.purTypesByCodes(context, codes);
            if (mdMap != null && !mdMap.isEmpty()) {
                return mdMap.values().stream()
                        .filter(Objects::nonNull)
                        .map(c -> {
                            PurType pt = new PurType();
                            pt.setId(c.getId());
                            pt.setCompanyId(context.getCompanyId());
                            pt.setCode(c.getCode());
                            pt.setName(c.getName());
                            pt.setDescription(c.getDescription());
                            pt.setType(MdPurchasingCategoryFields.text(c, "type"));
                            pt.setDuration(MdPurchasingCategoryFields.duration(c));
                            pt.setTransType(MdPurchasingCategoryFields.text(c, "transType"));
                            pt.setItemType(MdPurchasingCategoryFields.text(c, "itemType"));
                            pt.setStatus(c.getStatus());
                            return pt;
                        })
                        .collect(Collectors.toList());
            }
        }
        try (Stream<PurType> stream = repo.getTypeByCodes(context.getCompanyId(), codes)) {
            return stream.toList();
        }
    }

    @Transactional
    public Map<String, Object> importList(RequestContext requestContext, boolean forceUpdate, List<PurTypeDTO> DTOs)
            throws Exception {
        Map<String, Object> result = new HashMap<>();
        List<PurType> created = new ArrayList<>();
        List<PurType> updated = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Set<String> codes = DTOs.stream().filter(Objects::nonNull)
                .map(PurTypeDTO::getCode).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<String, PurType> existingByCode;
        try (Stream<PurType> existing = repo.getTypeByCodes(requestContext.getCompanyId(), codes)) {
            existingByCode = existing.collect(Collectors.toMap(PurType::getCode, Function.identity()));
        }
        Set<String> seen = new HashSet<>();
        // Đọc cả tập trước khi xử lý; vòng lặp chỉ validate và dựng dữ liệu, ghi theo lô sau cùng.
        for (PurTypeDTO request : DTOs) {
            try {
                if (request == null) throw new IllegalArgumentException("Import row is required");
                validate(request);
                if (!seen.add(request.getCode())) throw new IllegalArgumentException("Duplicate import code");
                PurType existing = existingByCode.get(request.getCode());
                ValidateUtils.validateCode(request.getCode(),
                        forceUpdate && existing != null ? existing.getCode() : null);
                if (existing != null) {
                    if (!forceUpdate) throw new IllegalArgumentException("Code already exists");
                    existing.update(requestContext, request);
                    updated.add(existing);
                } else {
                    created.add(PurType.of(requestContext, request));
                }
            } catch (IllegalArgumentException | BusinessException exception) {
                errors.add("Error importing " + (request == null ? "null" : request.getCode()) + ": " + exception.getMessage());
            }
        }
        List<PurType> writes = new ArrayList<>(created);
        writes.addAll(updated);
        if (!writes.isEmpty()) repo.saveAll(writes);
        // Update cache
        created.forEach(row -> categoryPublisher.publish(requestContext, row));
        updated.forEach(row -> categoryPublisher.publish(requestContext, row));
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
