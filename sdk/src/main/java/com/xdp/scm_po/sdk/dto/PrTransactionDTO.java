package com.xdp.scm_po.sdk.dto;

import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.ObjectUtils;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong Chi tiet yeu cau mua hang
public class PrTransactionDTO extends XDPBaseDTO {

    Long checkId;

    String code;

    Long prHeaderId;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    Long itemId;

    String itemCode;

    String itemName;

    String unit;

    String unitBase;

    Double unitCost;

    Double quantity;

    Double poQuantityReceived;

    Double quantityRemain;

    // Tong tien nguyen te
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount * exchangeRate
    BigDecimal baseAmount;

    String description;

    List<InfoExchangeDTO> infoExchanges;

    public BigDecimal getBaseAmount(Double rate) {
        if (baseAmount == null || rate == null || rate <= 0) {
            return BigDecimal.ZERO;
        }
        return baseAmount.multiply(BigDecimal.valueOf(rate));
    }

    public PrTransactionDTO(Long id, String code, Long prHeaderId, Long siteId, Long warehouseId, Long itemId, String itemName,
                            String unit, String unitBase, Double unitCost, Double quantity, Double poQuantityReceived,
                            BigDecimal totalAmount, BigDecimal baseAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.prHeaderId = prHeaderId;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.unit = unit;
        this.unitBase = unitBase;
        this.unitCost = unitCost;
        this.quantity = quantity;
        this.poQuantityReceived = poQuantityReceived;
        this.quantityRemain = (quantity != null ? quantity : 0.0) - (poQuantityReceived != null ? poQuantityReceived : 0.0);
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.description = description;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
