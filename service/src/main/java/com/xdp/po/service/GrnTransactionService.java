package com.xdp.po.service;

import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.cache.PoTransactionCacheService;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.search.GrnTransactionSearch;
import com.xdp.po.model.GrnHeader;
import com.xdp.po.model.GrnTransaction;
import com.xdp.po.repository.GrnHeaderRepo;
import com.xdp.po.repository.GrnTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_po.sdk.dto.GrnTransactionDTO;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;
import com.xdp.scm_po.sdk.dto.request.GrnTransactionRequest;
import com.xdp.scm_po.sdk.dto.request.PoRequest;
import com.xdp.scm_po.sdk.dto.response.PoResponse;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import static com.xdp.po.utils.ApplicationConstants.*;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class GrnTransactionService {

    final GrnTransactionRepo repo;
    final GrnHeaderRepo grnHeaderRepo;

    final SupportService supportService;
    final GrnHeaderService grnHeaderService;
    final PoHeaderService poHeaderService;
    final PoTransactionService poTransactionService;
    final PoTransactionCacheService poTransactionCacheService;

    final SharedItemAPI sharedItemAPI;

    @Transactional(readOnly = true)
    public Page<GrnTransaction> search(RequestContext context, GrnTransactionSearch search, Pageable pageable) {
        return repo.search(
                context.getCompanyId(),
                search.getGrnHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.getStatus(),
                pageable
        );
    }

    @Transactional
    public void processSave(RequestContext context, Long grnHeaderId, List<GrnTransactionRequest> requests) {
        if (ObjectUtils.isEmpty(requests)) {
            throw new BusinessException(ValidationCode.request_required);
        }

        GrnHeader grnHeader = grnHeaderRepo
                .findByCompanyIdAndId(context.getCompanyId(), grnHeaderId)
                .orElseThrow(() -> new EntityNotFoundException(GrnHeader.class, grnHeaderId));

        Map<Long, GrnTransaction> existTransactionByMap =
                repo.findByCompanyIdAndGrnHeaderId(context.getCompanyId(), grnHeaderId)
                        .collect(Collectors.toMap(GrnTransaction::getId, item -> item));

        // Chi cho phep thao tac voi Tao moi
        if (!Objects.equals(grnHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        Map<Long, GrnTransactionRequest> poHeaderRequestByMap = new HashMap<>();
        Map<Long, GrnTransactionRequest> poTransactionRequestByMap = new HashMap<>();

        requests.forEach(request -> {
            if (ObjectUtils.isEmpty(request.getId())) {
                throw new BusinessException(ValidationCode.grn_transaction_not_blank_site_id);
            }
            if (ObjectUtils.isEmpty(request.getType())) {
                throw new BusinessException(ValidationCode.grn_transaction_not_blank_type);
            }

            if ("HEADER".equalsIgnoreCase(request.getType())) {
                poHeaderRequestByMap.put(request.getId(), request);
            } else if ("ITEM".equalsIgnoreCase(request.getType())) {
                poTransactionRequestByMap.put(request.getId(), request);
            }
        });

        PoRequest poRequest = PoRequest
                .builder()
                .headerIds(poHeaderRequestByMap.keySet())
                .transactionIds(poTransactionRequestByMap.keySet())
                .build();
        PoResponse poResponse = poTransactionCacheService.getListBy(context, poRequest);

        List<PoTransactionDTO> allDTOs = new ArrayList<>();
        if (ObjectUtils.isNotEmpty(poResponse.getListByHeaderIds())) {
            allDTOs.addAll(poResponse.getListByHeaderIds());
        }
        if (ObjectUtils.isNotEmpty(poResponse.getListByTransactionIds())) {
            allDTOs.addAll(poResponse.getListByTransactionIds());
        }

        List<Long> itemIds = allDTOs.stream()
                .map(PoTransactionDTO::getItemId)
                .collect(Collectors.toList());

        // Lay thong tin Item
        Map<Long, ItemDTO> itemDTOByMap = sharedItemAPI.getByIds(context.getCompanyId(), context.getRequester(), itemIds)
                .stream()
                .collect(Collectors.toMap(ItemDTO::getId, i -> i));

        // Xu ly lay ra nhung thang chua co de them moi
        for (PoTransactionDTO dto : allDTOs) {
            GrnTransactionRequest req = poHeaderRequestByMap.getOrDefault(dto.getPoHeaderId(),
                    poTransactionRequestByMap.getOrDefault(dto.getId(), new GrnTransactionRequest()));

            BigDecimal quantity = BigDecimal.valueOf(ObjectUtils.isNotEmpty(req.getQuantity()) ? req.getQuantity() : dto.getQuantity());
            BigDecimal unitCost = ObjectUtils.isNotEmpty(req.getUnitCost()) ? BigDecimal.valueOf(req.getUnitCost()) : dto.getUnitCost();
            BigDecimal totalAmount = quantity.multiply(unitCost);

            GrnTransaction grnTransaction = existTransactionByMap.get(dto.getId());
            if (ObjectUtils.isEmpty(grnTransaction)) {
                ItemDTO item = itemDTOByMap.get(dto.getItemId());
                String itemCode = Optional.of(item.getCode()).orElse(null);
                String code = generateCode(context, grnHeader);

                grnTransaction = GrnTransaction.build(
                        context, grnHeader, dto, itemCode,
                        quantity, unitCost, totalAmount, code
                );

                // Validate transaction
                validate(grnTransaction);
            } else {
                grnTransaction.setQuantity(quantity.doubleValue());
                grnTransaction.setUnitCost(unitCost);
                grnTransaction.setTotalAmount(totalAmount);
            }

            existTransactionByMap.put(dto.getId(), grnTransaction);
        }

        // Tinh tong
        BigDecimal invTotalAmount = getTotalAmount(existTransactionByMap.values().stream().toList());
        grnHeader.setTotalAmount(invTotalAmount.doubleValue());

        // Save
        grnHeaderRepo.save(grnHeader);
        repo.saveAll(existTransactionByMap.values());
    }

    @Transactional
    public GrnTransaction create(RequestContext context, Long grnHeaderId, GrnTransactionDTO dto) {
        validate(context, dto);
        GrnHeader grnHeader = grnHeaderService.getById(context, grnHeaderId);
        dto.setCode(generateCode(context, grnHeader));
        GrnTransaction entity = GrnTransaction.create(context, grnHeader, dto);
        return repo.save(entity);
    }

    @Transactional
    public GrnTransaction update(RequestContext context, Long id, GrnTransactionDTO dto) {
        validate(context, dto);
        GrnTransaction entity = getById(context, id);
        grnHeaderService.getById(context, dto.getGrnHeaderId());
        entity.update(context, dto);
        return repo.save(entity);
    }

    @Transactional
    public void delete(RequestContext context, Long id) {
        GrnTransaction entity = getById(context, id);
        GrnHeader poHeader = grnHeaderService.getById(context, entity.getGrnHeaderId());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(poHeader.getStatus(), STATUS_NEW)) {
            throw new BusinessException(ValidationCode.not_support_state);
        }

        repo.delete(entity);
    }

    @Transactional(readOnly = true)
    public GrnTransaction getById(RequestContext context, Long id) {
        return repo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(GrnTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<GrnTransactionDTO> getByGrnHeaderId(RequestContext context, Long grnHeaderId) {
        return repo.getGrnTransactionBy(context.getCompanyId(), grnHeaderId, Set.of(-1L), Set.of(-1L), -1).toList();
    }

    @Transactional(readOnly = true)
    public List<GrnTransactionDTO> getByGrnHeaderCode(RequestContext context, String poHeaderCode) {
        return repo.getGrnTransactionBy(context.getCompanyId(), poHeaderCode, -1).toList();
    }

    private void validate(RequestContext context, GrnTransactionDTO dto) {
        poHeaderService.getById(context, dto.getPoHeaderId());
        poTransactionService.getById(context, dto.getPoTransactionId());

        if (ObjectUtils.isEmpty(dto.getItemId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(dto.getSiteId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_site_id);
        }
        if (ObjectUtils.isEmpty(dto.getWarehouseId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_warehouse_id);
        }
        if (ObjectUtils.isEmpty(dto.getUnit())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_unit);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_quantity);
        }
    }

    private void validate(GrnTransaction entity) {
        if (ObjectUtils.isEmpty(entity.getGrnHeaderId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_grn_header_id);
        }
        if (ObjectUtils.isEmpty(entity.getItemId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_item_id);
        }
        if (ObjectUtils.isEmpty(entity.getWarehouseId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_warehouse_id);
        }
        if (ObjectUtils.isEmpty(entity.getSiteId())) {
            throw new BusinessException(ValidationCode.grn_transaction_not_blank_site_id);
        }
    }

    private BigDecimal getTotalAmount(List<GrnTransaction> transactions) {
        BigDecimal invTotalAmount = BigDecimal.ZERO;
        for (GrnTransaction transaction : transactions) {
            if (ObjectUtils.isNotEmpty(transaction.getTotalAmount())) {
                invTotalAmount = invTotalAmount.add(transaction.getTotalAmount());
            }
        }
        return invTotalAmount;
    }

    public String generateCode(RequestContext context, GrnHeader header) {
        return supportService.generateCode(
                context,
                EntityType.grn_transaction,
                Map.of(GenCodeType.GRN_HEADER.getValue(), header.getCode())
        );
    }

}
