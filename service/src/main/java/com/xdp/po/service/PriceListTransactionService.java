package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.PriceListHeaderDTO;
import com.xdp.po.dto.PriceListTransactionDTO;
import com.xdp.po.dto.search.PriceListTransactionSearch;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.PriceListTransaction;
import com.xdp.po.repository.PriceListTransactionRepo;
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

    final SharedItemWarehouseAPI sharedItemWarehouseAPI;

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
    public PriceListTransaction findById(RequestContext context, Long id) {
        return priceListTransactionRepo.findByCompanyIdAndId(context.getCompanyId(), id)
                .orElseThrow(() -> new EntityNotFoundException(PriceListTransaction.class, id));
    }

    @Transactional(readOnly = true)
    public List<PriceListTransactionDTO> findByHeaderId(RequestContext context, Long headerId) {
        try (Stream<PriceListTransactionDTO> stream =
                     priceListTransactionRepo.getByHeaderId(context.getCompanyId(), headerId)) {
            List<PriceListTransactionDTO> list = stream.toList();
            processBindData(context, list);
            return list;
        } catch (Exception ex) {
            log.error("---> Error find PriceListTransaction by headerId {}", headerId, ex);
            return List.of();
        }
    }

    @Transactional(readOnly = true)
    public Stream<PriceListTransactionDTO> getByHeaderId(RequestContext context, Long headerId) {
        return priceListTransactionRepo.getByHeaderId(context.getCompanyId(), headerId);
    }

    @Transactional(readOnly = true)
    public Stream<PriceListTransactionDTO> findByHeaderIds(RequestContext context, Set<Long> headerIds) {
        return priceListTransactionRepo.findByHeaderIds(context.getCompanyId(), headerIds);
    }

    @Transactional(readOnly = true)
    public Stream<PriceListTransactionDTO> getByIds(RequestContext context, Set<Long> ids) {
        return priceListTransactionRepo.getByIds(context.getCompanyId(), ids);
    }

    @Transactional(readOnly = true)
    public List<PriceListTransactionDTO> getByHeaderCode(RequestContext context, String headerCode) {
        try (Stream<PriceListTransactionDTO> stream =
                     priceListTransactionRepo.getByHeaderCode(context.getCompanyId(), headerCode)) {
            return stream.toList();
        }
    }

    @Transactional(readOnly = true)
    public Page<PriceListTransactionDTO> search(RequestContext context, PriceListTransactionSearch search, Pageable pageable) {
        Page<PriceListTransactionDTO> page = priceListTransactionRepo.search(
                context.getCompanyId(),
                search.getHeaderId(),
                search.getItemId(),
                search.getSiteId(),
                search.getStatus(),
                pageable
        );
        List<PriceListTransactionDTO> list = page.stream().toList();

        if (ObjectUtils.isEmpty(list)) {
            return new PageImpl<>(list, pageable, 0);
        }

        return new PageImpl<>(list, pageable, page.getTotalElements());
    }

    public void processBindData(RequestContext context, List<PriceListTransactionDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        Set<Long> itemIds = new HashSet<>();
        List<InfoExchangeDTO> exchangeDTOs = new ArrayList<>();
        list.forEach(dto -> {
            if (ObjectUtils.isNotEmpty(dto.getItemId())) {
                itemIds.add(dto.getItemId());
            }

            InfoExchangeDTO infoExchangeDTO = InfoExchangeDTO.builder()
                    .siteId(dto.getSiteId())
                    .warehouseId(dto.getWarehouseId())
                    .itemId(dto.getItemId())
                    .build();
            exchangeDTOs.add(infoExchangeDTO);
        });

        List<ItemDTO> itemDTOs = itemClient.getByIds(context, itemIds);
        Map<Long, ItemDTO> itemDTOByMap = ObjectUtils.isNotEmpty(itemDTOs)
                ? itemDTOs.stream().collect(Collectors.toMap(ItemDTO::getId, item -> item))
                : new HashMap<>();

        List<InfoExchangeDTO> infoExchangeDTOs = sharedItemWarehouseAPI.getInfoExchanges(context, exchangeDTOs);
        Map<String, List<InfoExchangeDTO>> infoExchangeDTOsByMap = ObjectUtils.isNotEmpty(infoExchangeDTOs)
                ? infoExchangeDTOs.stream().collect(Collectors.groupingBy(item -> StringUtils.buildMultiKey(item.getSiteId(), item.getWarehouseId(), item.getItemId())))
                : new HashMap<>();

        list.forEach(dto -> {
            ItemDTO itemDTO = itemDTOByMap.get(dto.getItemId());
            if (ObjectUtils.isNotEmpty(itemDTO)) {
                dto.setItemCode(itemDTO.getCode());
                dto.setItemName(itemDTO.getName());
                dto.setItemType(itemDTO.getItemType());
                dto.setGoodsGroupCode(itemDTO.getGoodsGroupCode());
                if (ObjectUtils.isEmpty(dto.getUnitBase())) {
                    dto.setUnitBase(itemDTO.getUnit());
                }
            }

            String key = StringUtils.buildMultiKey(dto.getSiteId(), dto.getWarehouseId(), dto.getItemId());
            List<InfoExchangeDTO> infoExchanges = infoExchangeDTOsByMap.get(key);
            dto.setInfoExchanges(infoExchanges);

            // Gia tri quy doi
            double rate = 1;
            if (!Objects.equals(dto.getUnit(), dto.getUnitBase()) && ObjectUtils.isNotEmpty(infoExchanges)) {
                InfoExchangeDTO exchangeDTO = infoExchanges.stream().filter(o -> Objects.equals(dto.getUnit(), o.getUnit())).findFirst().orElse(null);
                rate = ObjectUtils.isNotEmpty(exchangeDTO) && ObjectUtils.isNotEmpty(exchangeDTO.getRate()) ? exchangeDTO.getRate() : 1.0;
            }
            dto.setRate(rate);
            // dto.setBaseQuantity(dto.getQuantity() * rate);
        });
    }

}
