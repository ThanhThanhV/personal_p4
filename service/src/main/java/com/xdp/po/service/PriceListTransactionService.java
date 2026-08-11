package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.dto.search.PriceListTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.PriceListTransaction;
import com.xdp.po.repository.PriceListTransactionRepo;
import com.xdp.po.service.support.EntityReferenceResolver;
import com.xdp.scm_inv.sdk.api.SharedItemAPI;
import com.xdp.scm_inv.sdk.client.ItemClient;
import com.xdp.scm_inv.sdk.dto.InfoMessageDTO;
import com.xdp.scm_inv.sdk.dto.ItemDTO;
import com.xdp.scm_inv.sdk.dto.ItemExchangeDTO;
import com.xdp.scm_inv.sdk.dto.request.TransactionRequest;
import com.xdp.scm_inv.sdk.dto.response.InfoResponse;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.lib.utils.Constants.STATE_ACTIVE;
import static com.xdp.po.utils.ApplicationConstants.BusinessType;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PriceListTransactionService {

    final PriceListTransactionRepo priceListTransactionRepo;

    final PriceListHeaderService priceListHeaderService;

    final TransactionProcessor transactionProcessor;

    final ItemClient itemClient;
    final EntityReferenceResolver entityReferenceResolver;
    final SharedItemAPI sharedItemAPI;

    public InfoResponse processSave(
            RequestContext context, Long headerId,
            TransactionRequest<PriceListTransactionDTO> request
    ) {
        PriceListHeaderDTO headerDTO = priceListHeaderService.getById(context, headerId);

        // Chi xoa duoc khi Price List Header o trang thai Khoi tai
        if (!Objects.equals(headerDTO.getStatus(), STATE_ACTIVE)) {
            return InfoResponse.builder().error(false).build();
        }

        // Xu ly luu du lieu
        Map<Long, List<InfoMessageDTO>> infoMessages = transactionProcessor.process(context, BusinessType.PRICE_LIST.getValue(), headerDTO, request);

        InfoResponse response = InfoResponse.builder().build();
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    @Transactional(readOnly = true)
    public PriceListTransactionDTO findById(RequestContext context, Long id) {
        List<PriceListTransactionDTO> result = priceListTransactionRepo.getByIds(context.getCompanyId(), Set.of(id)).toList();
        if (result.isEmpty()) throw new EntityNotFoundException(PriceListTransaction.class, id);
        entityReferenceResolver.resolvePriceListTransactionDTOs(context, result);
        return result.getFirst();
    }

    @Transactional(readOnly = true)
    public List<PriceListTransactionDTO> findByHeaderId(RequestContext context, Long headerId) {
        try (Stream<PriceListTransactionDTO> stream =
                     priceListTransactionRepo.getByHeaderId(context.getCompanyId(), headerId)) {

            List<PriceListTransactionDTO> transactions = stream.toList();
            if (transactions.isEmpty()) {
                return List.of();
            }

            entityReferenceResolver.resolvePriceListTransactionDTOs(context, transactions);

            Set<String> itemCodes = transactions.stream()
                    .map(PriceListTransactionDTO::getItemCode)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            Map<String, ItemDTO> itemMap = itemCodes.isEmpty()
                    ? Collections.emptyMap()
                    : com.xdp.po.service.support.NullSafeCollections.emptyIfNull(
                            sharedItemAPI.getMapByCodes(context, itemCodes));

            for (PriceListTransactionDTO dto : transactions) {
                String itemCode = dto.getItemCode();
                if (itemCode == null) {
                    continue;
                }

                ItemDTO item = itemMap.get(itemCode);
                if (item == null) {
                    continue;
                }

                dto.setItemCode(item.getCode());
                dto.setItemName(item.getName());
                dto.setItemType(item.getItemType());
                dto.setGoodsGroupCode(item.getGoodsGroupCode());

                if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                    dto.setUnitBase(item.getUnit());
                }

                Set<String> exchanges = new HashSet<>();
                List<ItemExchangeDTO> itemExchanges = item.getExchanges();
                if (ObjectUtils.isNotEmpty(itemExchanges)) {
                    for (ItemExchangeDTO exchange : itemExchanges) {
                        if (exchange.getFromUnit() != null) {
                            exchanges.add(exchange.getFromUnit());
                        }
                        if (exchange.getToUnit() != null) {
                            exchanges.add(exchange.getToUnit());
                        }
                    }
                }
                dto.setExchanges(exchanges);
            }

            return transactions;
        } catch (Exception ex) {
            log.error("---> Error find PriceListTransaction by headerId {}", headerId, ex);
            return List.of();
        }
    }

    @Transactional(readOnly = true)
    public Stream<PriceListTransactionDTO> getByHeaderId(RequestContext context, Long headerId) {
        List<PriceListTransactionDTO> result;
        try (Stream<PriceListTransactionDTO> stream = priceListTransactionRepo.getByHeaderId(context.getCompanyId(), headerId)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolvePriceListTransactionDTOs(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public Stream<PriceListTransactionDTO> findByHeaderIds(RequestContext context, Set<Long> headerIds) {
        List<PriceListTransactionDTO> result;
        try (Stream<PriceListTransactionDTO> stream = priceListTransactionRepo.findByHeaderIds(context.getCompanyId(), headerIds)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolvePriceListTransactionDTOs(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public Stream<PriceListTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        List<PriceListTransactionDTO> result;
        try (Stream<PriceListTransactionDTO> stream = priceListTransactionRepo.getByIds(context.getCompanyId(), ids)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolvePriceListTransactionDTOs(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public List<PriceListTransactionDTO> getByHeaderCode(RequestContext context, String headerCode) {
        try (Stream<PriceListTransactionDTO> stream =
                     priceListTransactionRepo.getByHeaderCode(context.getCompanyId(), headerCode)) {
            List<PriceListTransactionDTO> result = stream.toList();
            entityReferenceResolver.resolvePriceListTransactionDTOs(context, result);
            return result;
        }
    }

    @Transactional(readOnly = true)
    public Page<PriceListTransactionDTO> search(RequestContext context, PriceListTransactionSearch search, Pageable pageable) {
        entityReferenceResolver.resolveSearchReferences(context, search);

        Page<PriceListTransactionDTO> page = priceListTransactionRepo.search(
                context.getCompanyId(),
                search.getHeaderId(),
                search.getItemId(),
                search.getStatus(),
                pageable
        );
        List<PriceListTransactionDTO> list = page.stream().toList();

        if (ObjectUtils.isEmpty(list)) {
            return new PageImpl<>(list, pageable, 0);
        }

        entityReferenceResolver.resolvePriceListTransactionDTOs(context, list);

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

}
