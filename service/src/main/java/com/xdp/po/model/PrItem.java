package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrItemRequest;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;


@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "po_group_idx", columnList = "companyId, prId"),
})
@SuperBuilder
@IdClass(Identity.class)
public class PrItem extends PersistableEntity<Long> {
    @Id
    private Long id;
    private Long prId;
    private Long itemId;
    private String itemName;

    private String unitRequest;
    private String unitBase;

    private Double unitCost;
    private Double quantity;

    //Tổng tiền nguyên tệ
    private Double totalAmount;
    //tổng tiền bản tệ = totalAmount  * exchangeRate
    private Double baseAmount;

    private String description;

    public static PrItem of(RequestContext context, Double rate, PrItemRequest dto) {
        return PrItem.builder()
                .id(SnowflakeId.getInstance().nextId())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .prId(dto.getPrId())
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

    public void changeStatus(RequestContext context, Integer status) {
        this.setStatus(status);
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public void updateFrom(RequestContext context,Double rate, PrItemRequest request) {
        this.setPrId(request.getPrId());
        this.setItemId(request.getItemId());
        this.setUnitBase(request.getUnitBase());
        this.setUnitRequest(request.getUnitRequest());
        this.setTotalAmount(request.getTotalAmount());
        this.setBaseAmount(request.getBaseAmount(rate));
        this.setUnitCost(request.getUnitCost());
        this.setQuantity(request.getQuantity());
        this.setDescription(request.getDescription());
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }
}