package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PoItemDTO;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PoItemRequest;
import com.xdp.po.dto.response.BasePrHeader;
import com.xdp.po.dto.response.BasePrItem;
import com.xdp.po.dto.search.PoItemSearch;
import com.xdp.po.mapper.PoItemMapper;
import com.xdp.po.model.PoHeader;
import com.xdp.po.model.PoItem;
import com.xdp.po.repository.PoItemRepo;
import com.xdp.po.repository.PrHeaderRepo;
import com.xdp.po.repository.PrItemRepo;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.ValidateUtils;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PoItemService {

    final PoItemRepo repo;
    final PrHeaderRepo prHeaderRepo;
    final PrItemRepo prItemRepo;

    final PoHeaderService poHeaderService;

    @Transactional(readOnly = true)
    public Page<PoItem> search(RequestContext context, PoItemSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getPoHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional
    public List<PoItem> processSave(RequestContext context, Long poHeaderId, PoItemRequest request) {
        poHeaderService.getById(context, poHeaderId);

        Set<Long> deleteIds = request.getDeleteIds();
        List<PoItemDTO> DTOs = request.getItems();

        if (ObjectUtils.isEmpty(DTOs)) {
            throw new BusinessException(ApplicationConstants.ValidationCode.request_required);
        }

        if (ObjectUtils.isNotEmpty(deleteIds) && !deleteIds.contains(-1L)) {
            repo.deleteByCompanyIdAndIdIn(context.getCompanyId(), deleteIds);
        }

        List<PoItem> processEntities = new ArrayList<>();
        Set<Long> prHeaderIds = new HashSet<>();
        Set<Long> prItemIds = new HashSet<>();

        // Lay ra tat ca PrHeaderId, PrItemId de validate
        DTOs.forEach(dto -> {
            Optional.ofNullable(dto.getPrHeaderId()).ifPresent(prHeaderIds::add);
            Optional.ofNullable(dto.getPrItemId()).ifPresent(prItemIds::add);
        });

        // Lay du lieu cu de cap nhap
        Map<Long, PoItem> existingByMap = repo.getPoItemsBy(context.getCompanyId(), poHeaderId, deleteIds)
                .collect(Collectors.toMap(PoItem::getId, poItem -> poItem));

        // Lay du lieu PrHeader theo prHeaderIds
        Map<Long, BasePrHeader> prHeaderByMap = prHeaderRepo.findByIds(context.getCompanyId(), prHeaderIds)
                .collect(Collectors.toMap(BasePrHeader::getId, prHeader -> prHeader));

        // Lay du lieu PrItem theo prItemIds
        Map<Long, BasePrItem> prItemByMap = prItemRepo.findByIds(context.getCompanyId(), prItemIds)
                .collect(Collectors.toMap(BasePrItem::getId, prItem -> prItem));

        // Validate & Map du lieu moi (Item, Site, Warehouse)... tu ScmInvService... lam sau

        DTOs.forEach(dto -> {
            ValidateUtils.checkExists(prHeaderByMap, dto.getPrHeaderId(), ApplicationConstants.ValidationCode.pr_header_not_found);
            ValidateUtils.checkExists(prItemByMap, dto.getPrItemId(), ApplicationConstants.ValidationCode.pr_item_not_found);

            // Validate du lieu
            validate(dto);

            if (ObjectUtils.isEmpty(dto.getId())) {
                processEntities.add(PoItemMapper.create(context, poHeaderId, dto));
            } else {
                PoItem existing = existingByMap.get(dto.getId());
                if (ObjectUtils.isEmpty(existing)) {
                    throw new BusinessException(ApplicationConstants.ValidationCode.not_found);
                }
                PoItemMapper.update(context, existing, dto);
                processEntities.add(existing);
            }
        });

        return repo.saveAll(processEntities);
    }

    @Transactional
    public PoItem create(RequestContext context, Long poHeaderId, PoItemDTO dto) {
        validate(dto);
        PoHeader poHeader = poHeaderService.getById(context, poHeaderId);
        PoItem entity = PoItemMapper.create(context, poHeader.getId(), dto);
        return repo.save(entity);
    }

    @Transactional
    public PoItem update(RequestContext context, Long id, PoItemDTO dto) {
        validate(dto);
        PoItem entity = getById(context, id);
        poHeaderService.getById(context, dto.getPrHeaderId());
        PoItemMapper.update(context, entity, dto);
        return repo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        PoItem entity = getById(context, id);
        repo.delete(entity);
    }

    @Transactional(readOnly = true)
    public PoItem getById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PoItem.class, id));
    }

    @Transactional(readOnly = true)
    public List<PoItem> getByPoHeaderId(RequestContext context, Long poHeaderId) {
        return repo.findByCompanyIdAndPoHeaderId(context.getCompanyId(), poHeaderId).toList();
    }

    private void validate(PoItemDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_item_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_item_not_blank_site_id);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_item_not_blank_warehouse_id);
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_item_not_blank_unit);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ApplicationConstants.ValidationCode.po_item_not_blank_quantity);
        }
    }

}
