package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.RequestContext;
import com.xdp.po.dto.request.PrTransactionRequest;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

@Entity
@Data
@RequiredArgsConstructor
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@Table(indexes = {
        @Index(name = "pr_transaction_idx", columnList = "companyId, prHeaderId"),
})
@SuperBuilder
@IdClass(Identity.class)
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
public class PrTransaction extends PersistableEntity<Long> {

    @Id
    Long id;

    Long prHeaderId;

    Long itemId;

    String itemName;

    String unitRequest;

    String unitBase;

    Double unitCost;

    Double quantity;

    // Tong tien nguyen te
    Double totalAmount;

    // Tong tien ban te = totalAmount * exchangeRate
    Double baseAmount;

    @Column(columnDefinition = "text")
    String description;

    public static PrTransaction create(RequestContext context, Double rate, PrTransactionRequest dto) {
        return of(context, dto.getPrHeaderId(), rate, dto);
    }

    public static PrTransaction create(RequestContext context, Long invHeaderId, Double rate, PrTransactionRequest dto) {
        return of(context, invHeaderId, rate, dto);
    }

    public void update(RequestContext context, PrTransactionRequest dto, Double rate) {
        this.setPrHeaderId(dto.getPrHeaderId());
        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setUnitBase(dto.getUnitBase());
        this.setUnitRequest(dto.getUnitRequest());
        this.setTotalAmount(dto.getTotalAmount());
        this.setBaseAmount(dto.getBaseAmount(rate));
        this.setUnitCost(dto.getUnitCost());
        this.setQuantity(dto.getQuantity());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public void changeStatus(RequestContext context, Integer status) {
        this.setStatus(status);
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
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

}