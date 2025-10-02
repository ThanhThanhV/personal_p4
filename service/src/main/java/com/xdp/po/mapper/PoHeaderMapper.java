package com.xdp.po.mapper;

import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.model.PoHeader;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PoHeaderDTO;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class PoHeaderMapper {

    public static PoHeader create(RequestContext context, PoHeaderDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return PoHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id))) // Tam thoi chua co tu sinh ma code
                .name(dto.getName())
                .type(dto.getType())
                .transType(dto.getTransType())
                .supplier(dto.getSupplier())
                .address(dto.getAddress())
                .purOrgId(dto.getPurOrgId())
                .purGroupId(dto.getPurGroupId())
                .currency(dto.getCurrency())
                .exchangeType(dto.getExchangeType())
                .exchangeRateEffectDate(dto.getExchangeRateEffectDate())
                .exchangeRate(dto.getExchangeRate())
                .orderRequestDate(dto.getOrderRequestDate())
                .orderDate(dto.getOrderDate())
                .deliveryDate(dto.getDeliveryDate())
                .latestGoodsReceiptDate(dto.getLatestGoodsReceiptDate())
                .paymentTerm(dto.getPaymentTerm())
                .deliveryTerms(dto.getDeliveryTerms())
                .totalGoodsReceiptValue(dto.getTotalGoodsReceiptValue())
                .totalAmount(dto.getTotalAmount())
                .baseAmount(dto.getBaseAmount())
                .requester(dto.getRequester())
                .description(dto.getDescription())
                .responsibleId(dto.getResponsibleId())
                .processInstanceId(dto.getProcessInstanceId())
                .state(dto.getState())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public static PoHeader update(RequestContext context, PoHeader entity, PoHeaderDTO dto) {
        entity.setCode(dto.getCode());
        entity.setName(dto.getName());
        entity.setType(dto.getType());
        entity.setTransType(dto.getTransType());
        entity.setSupplier(dto.getSupplier());
        entity.setAddress(dto.getAddress());
        entity.setPurOrgId(dto.getPurOrgId());
        entity.setPurGroupId(dto.getPurGroupId());
        entity.setCurrency(dto.getCurrency());
        entity.setExchangeType(dto.getExchangeType());
        entity.setExchangeRateEffectDate(dto.getExchangeRateEffectDate());
        entity.setExchangeRate(dto.getExchangeRate());
        entity.setOrderRequestDate(dto.getOrderRequestDate());
        entity.setOrderDate(dto.getOrderDate());
        entity.setDeliveryDate(dto.getDeliveryDate());
        entity.setLatestGoodsReceiptDate(dto.getLatestGoodsReceiptDate());
        entity.setPaymentTerm(dto.getPaymentTerm());
        entity.setDeliveryTerms(dto.getDeliveryTerms());
        entity.setTotalGoodsReceiptValue(dto.getTotalGoodsReceiptValue());
        entity.setTotalAmount(dto.getTotalAmount());
        entity.setBaseAmount(dto.getBaseAmount());
        entity.setRequester(dto.getRequester());
        entity.setDescription(dto.getDescription());

        // Audit
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());

        return entity;
    }

    public static void changeStatus(RequestContext context, PoHeader entity, Integer status) {
        entity.setStatus(status);
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());
    }

    public static PoHeaderDTO toDTO(PoHeader entity) {
        return MapperUtils.map(entity, new PoHeaderDTO());
    }

    public static List<PoHeaderDTO> toDTOs(List<PoHeader> entities) {
        return entities.stream().map(PoHeaderMapper::toDTO).collect(Collectors.toList());
    }

}
