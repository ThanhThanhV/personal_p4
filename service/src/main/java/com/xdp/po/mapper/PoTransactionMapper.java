package com.xdp.po.mapper;

import com.xdp.lib.utils.MapperUtils;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.model.PoTransaction;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.PoTransactionDTO;

import java.util.List;
import java.util.stream.Collectors;

public class PoTransactionMapper {

    public static PoTransaction create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        return PoTransaction.builder()
                .id(SnowflakeId.getInstance().nextId())
                .poHeaderId(poHeaderId)
                .prCode(dto.getPrCode())
                .prHeaderId(dto.getPrHeaderId())
                .prTransactionId(dto.getPrTransactionId())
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

    public static PoTransaction update(RequestContext context, PoTransaction entity, PoTransactionDTO dto) {
        entity.setPrCode(dto.getPrCode());
        entity.setPrHeaderId(dto.getPrHeaderId());
        entity.setPrTransactionId(dto.getPrTransactionId());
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

    public static PoTransactionDTO toDTO(PoTransaction entity) {
        return MapperUtils.map(entity, new PoTransactionDTO());
    }

    public static List<PoTransactionDTO> toDTOs(List<PoTransaction> entities) {
        return entities.stream().map(PoTransactionMapper::toDTO).collect(Collectors.toList());
    }

}
