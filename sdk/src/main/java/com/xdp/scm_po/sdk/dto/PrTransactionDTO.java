package com.xdp.scm_po.sdk.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.util.Date;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong Chi tiet yeu cau mua hang
public class PrTransactionDTO extends XDPBaseDTO {

    String code;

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

    String description;

    public Double getBaseAmount(Double rate) {
        if (ObjectUtils.isNotEmpty(rate) && rate > 0) {
            return baseAmount * rate;
        }
        return 0D;
    }

    public PrTransactionDTO(Long id, String code, Long prHeaderId, Long itemId, String itemName, String unitRequest, String unitBase,
                            Double unitCost, Double quantity, Double totalAmount, Double baseAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.prHeaderId = prHeaderId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.unitRequest = unitRequest;
        this.unitBase = unitBase;
        this.unitCost = unitCost;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.description = description;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
