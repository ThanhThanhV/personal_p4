package com.xdp.po.service;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.exceptions.EntityNotFoundException;
import com.xdp.po.dto.QuotationDTO;
import com.xdp.po.dto.QuotationDetailDTO;
import com.xdp.po.handler.transaction.TransactionProcessor;
import com.xdp.po.model.QuotationDetail;
import com.xdp.po.repository.QuotationDetailRepo;
import com.xdp.scm_inv.sdk.api.SharedItemWarehouseAPI;
import com.xdp.po.service.support.EntityReferenceResolver;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.xdp.po.utils.ApplicationConstants.BusinessType;
import static com.xdp.po.utils.ApplicationConstants.STATUS_NEW;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class QuotationDetailService {

    final QuotationDetailRepo quotationDetailRepo;

    final QuotationService quotationService;

    final TransactionProcessor transactionProcessor;

    final ItemClient itemClient;
    final SharedItemWarehouseAPI sharedItemWarehouseAPI;
    final EntityReferenceResolver entityReferenceResolver;

    public InfoResponse processSave(
            RequestContext context, Long quotationId,
            TransactionRequest<QuotationDetailDTO> request
    ) {
        QuotationDTO quotationDTO = quotationService.getById(context, quotationId);

        // Chi xoa duoc khi Quotation o trang thai MOI
        if (!Objects.equals(quotationDTO.getStatus(), STATUS_NEW)) {
            return InfoResponse.builder().error(false).build();
        }

        // Xu ly luu du lieu
        Map<Long, List<InfoMessageDTO>> infoMessages = transactionProcessor.process(context, BusinessType.QUOTATION.getValue(), quotationDTO, request);

        InfoResponse response = InfoResponse.builder().build();
        if (ObjectUtils.isNotEmpty(infoMessages)) {
            response.setError(true);
            response.setInfoMessages(infoMessages);
        }

        return response;
    }

    @Transactional(readOnly = true)
    public QuotationDetailDTO findById(RequestContext context, Long id) {
        List<QuotationDetailDTO> result = quotationDetailRepo.getByIds(context.getCompanyId(), Set.of(id)).toList();
        if (result.isEmpty()) throw new EntityNotFoundException(QuotationDetail.class, id);
        entityReferenceResolver.resolveQuotationDetails(context, result);
        return result.getFirst();
    }

    @Transactional(readOnly = true)
    public Stream<QuotationDetailDTO> getByIds(RequestContext context, Set<Long> ids) {
        List<QuotationDetailDTO> result;
        try (Stream<QuotationDetailDTO> stream = quotationDetailRepo.getByIds(context.getCompanyId(), ids)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolveQuotationDetails(context, result);
        return result.stream();
    }

    @Transactional(readOnly = true)
    public List<QuotationDetailDTO> findByQuotationId(RequestContext context, Long quotationId) {
        List<QuotationDetailDTO> list;
        try (Stream<QuotationDetailDTO> stream = quotationDetailRepo.getByQuotationId(context.getCompanyId(), quotationId)) {
            list = stream.toList();
        }
        if (ObjectUtils.isEmpty(list)) {
            return Collections.emptyList();
        }
        processBindData(context, list);
        return list;
    }

    @Transactional(readOnly = true)
    public Stream<QuotationDetailDTO> findByQuotationIds(RequestContext context, Set<Long> quotationIds) {
        List<QuotationDetailDTO> result;
        try (Stream<QuotationDetailDTO> stream = quotationDetailRepo.findByQuotationIds(context.getCompanyId(), quotationIds)) {
            result = stream.toList();
        }
        entityReferenceResolver.resolveQuotationDetails(context, result);
        return result.stream();
    }

    public void processBindData(RequestContext context, List<QuotationDetailDTO> list) {
        if (ObjectUtils.isEmpty(list)) {
            return;
        }

        entityReferenceResolver.resolveQuotationDetails(context, list);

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

}
