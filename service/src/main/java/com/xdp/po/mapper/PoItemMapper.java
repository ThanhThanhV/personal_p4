package com.xdp.po.mapper;

import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PoItemDTO;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.model.PoItem;
import com.xdp.po.utils.ApplicationConstants;

import java.util.List;
import java.util.stream.Collectors;

public class PoItemMapper {

    public static PoItem create(RequestContext context, Long poHeaderId, PoItemDTO dto) {
        return PoItem.builder()
                .id(SnowflakeId.getInstance().nextId())
                .poHeaderId(poHeaderId)
                .prCode(dto.getPrCode())
                .prHeaderId(dto.getPrHeaderId())
                .prItemId(dto.getPrItemId())
                .itemId(dto.getItemId())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .build();
    }

    public static PoItem update(RequestContext context, PoItem entity, PoItemDTO dto) {
        entity.setPrCode(dto.getPrCode());
        entity.setPrHeaderId(dto.getPrHeaderId());
        entity.setPrItemId(dto.getPrItemId());
        entity.setItemId(dto.getItemId());
        entity.setItemName(dto.getItemName());
        entity.setSiteId(dto.getSiteId());
        entity.setWarehouseId(dto.getWarehouseId());
        entity.setUnit(dto.getUnit());
        entity.setQuantity(dto.getQuantity());
        entity.setUnitCost(dto.getUnitCost());
        entity.setTotalAmount(dto.getTotalAmount());
        entity.setDescription(dto.getDescription());

        // Audit
        entity.setModifiedDate(context.getRequestTime());
        entity.setUpdateBy(context.getRequester());

        return entity;
    }

    public static PoItemDTO toDTO(PoItem entity) {
        return MapperUtils.map(entity, new PoItemDTO());
    }

    public static List<PoItemDTO> toDTOs(List<PoItem> entities) {
        return entities.stream().map(PoItemMapper::toDTO).collect(Collectors.toList());
    }

}
