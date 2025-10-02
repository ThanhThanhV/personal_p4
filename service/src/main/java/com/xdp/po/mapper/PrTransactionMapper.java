package com.xdp.po.mapper;

import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrTransactionRequest;
import com.xdp.po.model.PrTransaction;

public class PrTransactionMapper {

    public static PrTransaction create(RequestContext context, Double rate, PrTransactionRequest dto) {
        return of(context, dto.getPrHeaderId(), rate, dto);
    }

    public static PrTransaction create(RequestContext context, Long invHeaderId, Double rate, PrTransactionRequest dto) {
        return of(context, invHeaderId, rate, dto);
    }

    private static PrTransaction of(RequestContext context, Long prHeaderId, Double rate, PrTransactionRequest dto) {
        return PrTransaction.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .prHeaderId(prHeaderId)
                .itemId(dto.getItemId())
                .itemName(dto.getItemName())
                .unitBase(dto.getUnitBase())
                .unitRequest(dto.getUnitRequest())
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
                .baseAmount(dto.getBaseAmount(rate))
                .quantity(dto.getQuantity())
                .description(dto.getDescription())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(Constants.ENTITY_ACTIVE)
                .build();
    }

    public static PrTransaction update(RequestContext context, PrTransaction entity, PrTransactionRequest dto, Double rate) {
        entity.setPrHeaderId(dto.getPrHeaderId());
        entity.setItemId(dto.getItemId());
        entity.setItemName(dto.getItemName());
        entity.setUnitBase(dto.getUnitBase());
        entity.setUnitRequest(dto.getUnitRequest());
        entity.setTotalAmount(dto.getTotalAmount());
        entity.setBaseAmount(dto.getBaseAmount(rate));
        entity.setUnitCost(dto.getUnitCost());
        entity.setQuantity(dto.getQuantity());
        entity.setDescription(dto.getDescription());

        // Audit
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());

        return entity;
    }

    public static void changeStatus(RequestContext context, PrTransaction entity, Integer status) {
        entity.setStatus(status);
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());
    }

}
