package com.xdp.po.mapper;

import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrItemRequest;
import com.xdp.po.model.PrItem;

public class PrItemMapper {

    public static PrItem create(RequestContext context, Double rate, PrItemRequest dto) {
        return of(context, dto.getPrId(), rate, dto);
    }

    public static PrItem create(RequestContext context, Long invHeaderId, Double rate, PrItemRequest dto) {
        return of(context, invHeaderId, rate, dto);
    }

    private static PrItem of(RequestContext context, Long prId, Double rate, PrItemRequest dto) {
        return PrItem.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .prId(prId)
                .itemId(dto.getItemId())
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

    public static PrItem update(RequestContext context, PrItem entity, PrItemRequest dto) {
        // Audit
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());

        return entity;
    }

}
