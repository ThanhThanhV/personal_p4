package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.BusinessException;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.dto.PrTransactionDTO;
import com.xdp.po.dto.search.PrTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.PrHeader;
import com.xdp.po.model.PrTransaction;
import com.xdp.po.repository.PrTransactionRepo;
import com.xdp.po.service.support.SupportService;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import com.xdp.scm_inv.sdk.utils.StringUtils;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.*;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrTransactionService {

    final PrTransactionRepo prTransactionRepo;

    final SupportService supportService;
    final PrHeaderService prHeaderService;

    final TransactionProcessor transactionProcessor;

    final ItemClient itemClient;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;
    final EntityReferenceResolver entityReferenceResolver;

    /*@Transactional
    public PrTransaction create(RequestContext context, Long prHeaderId, PrTransactionDTO dto) {
        PrHeader prHeader = prHeaderService.findById(context, prHeaderId);
        dto.setCode(generateCode(context, prHeader));
        validate(dto);
        PrTransaction entity = PrTransaction.create(context, prHeader, dto);
        return prTransactionRepo.save(entity);
    }*/

    /*@Transactional
    public PrTransaction update(RequestContext context, Long id, PrTransactionDTO dto) {
        PrTransaction entity = findById(context, id);
        PrHeader prHeader = prHeaderService.findById(context, entity.getHeaderId());
        validate(dto);
        entity.update(context, dto, prHeader);
        return prTransactionRepo.save(entity);
    }*/

    /*@Transactional
    public List<PrTransaction> createBatch(RequestContext context, Long prHeaderId, List<PrTransactionDTO> DTOs) {
        PrHeader prHeader = prHeaderService.findById(context, prHeaderId);

        if (ObjectUtils.isEmpty(DTOs)) {
            throw new BusinessException(ValidationCode.pr_header_not_blank_transaction);
        }

        List<PrTransaction> entities = DTOs.stream()
                .map(dto -> {
                    dto.setCode(generateCode(context, prHeader));
                    return PrTransaction.create(context, prHeader, dto);
                })
                .toList();

        return prTransactionRepo.saveAll(entities);
    }*/

    public InfoResponse processSaveV2(
            RequestContext context, Long headerId,
            TransactionRequest<PrTransactionDTO> request
    ) {
        PrHeaderDTO headerDTO = prHeaderService.getById(context, headerId);

        // Kiem tra chan ky
        supportService.checkIsOpenPeriod(context, ApplicationConstants.MODULE_ID.PO, headerDTO.getRequestDate());

        // Chi xoa duoc khi PO Header o trang thai MOI
        if (!Objects.equals(headerDTO.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
        }

        // Xu ly luu du lieu
        Map<Long, List<InfoMessageDTO>> infoMessages = transactionProcessor.process(context, BusinessType.PR.getValue(), headerDTO, request);

        InfoResponse response = InfoResponse.builder().build();
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    /*@Transactional
    public PrTransaction disable(RequestContext context, Long id) {
        return changeStatus(context, id, ENTITY_INACTIVE);
    }*/

    /*@Transactional
    public PrTransaction enable(RequestContext context, Long id) {
        return changeStatus(context, id, ENTITY_ACTIVE);
    }*/

    @Transactional
    public PrTransactionDTO changeStatus(RequestContext context, Long id, Integer status) {
        PrTransaction entity = findEntityById(context, id);
        entity.changeStatus(context, status);
        prTransactionRepo.save(entity);
        return findById(context, id);
    }

    @Transactional(readOnly = true)
    private PrTransaction findEntityById(RequestContext context, Long id) {
        return prTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PrTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public PrTransactionDTO findById(RequestContext context, Long id) {
        List<PrTransactionDTO> result = prTransactionRepo.getByIds(context.getCompanyId(), Set.of(id)).toList();
        if (result.isEmpty()) throw new EntityNotFoundException(PrTransaction.class, id);
        entityReferenceResolver.resolvePrTransactions(context, result);
        return result.getFirst();
    }

    @Transactional(readOnly = true)
    public List<PrTransactionDTO> findByHeaderId(RequestContext context, Long headerId) {
        List<PrTransactionDTO> list = prTransactionRepo.getByHeaderId(context.getCompanyId(), headerId).toList();
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        processBindData(context, list);

        return list;
    }

    @Transactional(readOnly = true)
    public Stream<PrTransactionDTO> getByHeaderId(RequestContext context, Long headerId) {
        List<PrTransactionDTO> result;
        try (Stream<PrTransactionDTO> stream = prTransactionRepo.getByHeaderId(context.getCompanyId(), headerId)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolvePrTransactions(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public Stream<PrTransactionDTO> findByHeaderIds(RequestContext context, Set<Long> headerIds) {
        List<PrTransactionDTO> result;
        try (Stream<PrTransactionDTO> stream = prTransactionRepo.findByHeaderIds(context.getCompanyId(), headerIds)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolvePrTransactions(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public Stream<PrTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        List<PrTransactionDTO> result;
        try (Stream<PrTransactionDTO> stream = prTransactionRepo.getByIds(context.getCompanyId(), ids)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolvePrTransactions(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public Page<PrTransactionDTO> search(RequestContext context, PrTransactionSearch search, Pageable pageable) {
        entityReferenceResolver.resolveSearchReferences(context, search);

        Page<PrTransactionDTO> page = prTransactionRepo.search(
                context.getCompanyId(),
                search.getHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getWarehouseId(),
                search.getStatus(),
                search.isRemainingStock(),
                pageable
        );
        List<PrTransactionDTO> list = page.stream().toList();

        if (ObjectUtils.isEmpty(list)) {
            return new PageImpl<>(list, pageable, 0);
        }

        processBindData(context, list);

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    protected List<PrTransactionDTO> listByHeaderIds(Long companyId, Set<Long> headerIds, boolean remainingStock) {
        if (ObjectUtils.isEmpty(headerIds)) {
            return Collections.emptyList();
        }
        return prTransactionRepo.getListDataByHeaderIds(companyId, headerIds, remainingStock)
                .map(PrTransactionDTO::toDTORef)
                .toList();
    }

    public void processBindData(RequestContext context, List<PrTransactionDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        entityReferenceResolver.resolvePrTransactions(context, list);

        Set<String> itemCodes = new HashSet<>();
        List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();
        list.forEach(dto -> {
            if (ObjectUtils.isNotEmpty(dto.getItemCode())) {
                itemCodes.add(dto.getItemCode());
            }

            InfoExchangeDTO infoExchangeDTO = InfoExchangeDTO.builder()
                    .siteCode(dto.getSiteCode())
                    .warehouseCode(dto.getWarehouseCode())
                    .itemCode(dto.getItemCode())
                    .build();
            exchangeDTOs.add(infoExchangeDTO);
        });

        List<ItemDTO> itemDTOs = itemClient.getByCode(context, itemCodes);
        Map<String, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getCode, item -> item))
                : new HashMap<>();

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context, exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteCode(), item.getWarehouseCode(), item.getItemCode())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOByMap.get(dto.getItemCode());
            if (ObjectUtils.isNotEmpty(itemDTO)) {
                dto.setItemCode(itemDTO.getCode());
                dto.setItemName(itemDTO.getName());
                dto.setItemType(itemDTO.getItemType());
                dto.setGoodsGroupCode(itemDTO.getGoodsGroupCode());
                if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                    dto.setUnitBase(itemDTO.getUnit());
                }
            }

            String key = StringUtils.buildMultiKey(dto.getSiteCode(), dto.getWarehouseCode(), dto.getItemCode());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);

            // Gia tri quy doi
            BigDecimal rate = BigDecimal.ONE;
            if (!Objects.equals(dto.getUnit(), dto.getUnitBase()) && ObjectUtils.isNotEmpty(infoExchanges)) {
                InfoExchangeDTO exchangeDTO = infoExchanges.stream().filter(o -> Objects.equals(dto.getUnit(), o.getUnit())).findFirst().orElse(null);
                rate = ObjectUtils.isNotEmpty(exchangeDTO) && ObjectUtils.isNotEmpty(exchangeDTO.getRate()) ? exchangeDTO.getRate() : BigDecimal.ONE;
            }
            dto.setRate(rate);
            dto.setBaseQuantity(dto.getQuantity().multiply(rate));
        });
    }

    private void validate(PrTransactionDTO dto) {
        if (ObjectUtils.isEmpty(dto.getItemCode())) {
            throw new BusinessException(ValidationCode.pr_transaction_not_blank_item);
        }
        if (ObjectUtils.isEmpty(dto.getQuantity())) {
            throw new BusinessException(ValidationCode.pr_transaction_not_blank_quantity);
        }
    }

    /*public String generateCode(RequestContext context, PrHeader header) {
        return supportService.generateCode(
                context,
                EntityType.pr_transaction,
                Map.of(GenCodeType.PR_HEADER.getValue(), header.getCode())
        );
    }*/

}
