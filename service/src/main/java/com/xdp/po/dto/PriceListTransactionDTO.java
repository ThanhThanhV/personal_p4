package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.util.Date;
import java.util.Optional;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bang gia
public class PriceListTransactionDTO extends BaseTransactionDTO {

    Long id;

    Long checkId;

    // ID Bang gia (Lay tu Bang gia trong scm_po_service.price_list_header)
    Long headerId;

    // Ma Bang gia (Lay tu Bang gia trong scm_po_service.price_list_header)
    String headerCode;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    // Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    // Long warehouseId;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    Long itemId;

    String itemCode;

    String itemName;

    String itemType;

    String goodsGroupCode;

    String unit;

    String unitBase;

    Double unitCost;

    String description;

    Set<String> exchanges;

    public PriceListTransactionDTO(Long id, Long headerId, String headerCode,
                                   Long itemId, String itemCode, String itemName,
                                   String unit, String unitBase, Double unitCost, String description,
                                   Long companyId, Date createDate, String createBy, Date modifiedDate,
                                   String updateBy, Long version, Integer status) {
        this.id = id;
        this.headerId = headerId;
        this.headerCode = headerCode;
        // this.siteId = siteId;
        // this.warehouseId = warehouseId;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.unit = unit;
        this.unitBase = unitBase;
        this.unitCost = unitCost;
        this.description = description;

        // Info Autit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }


    public static PriceListTransactionDTO create(
            RequestContext context,
            PriceListHeaderDTO headerDTO,
            PriceListTransactionDTO transactionDTO
    ) {
        Long id = SnowflakeId.getInstance().nextId();
        return PriceListTransactionDTO.builder()
                .id(Optional.ofNullable(transactionDTO.getId()).orElse(id))
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .headerId(headerDTO.getId())
                .headerCode(headerDTO.getCode())
                //.siteId(transactionDTO.getSiteId())
                //.warehouseId(transactionDTO.getWarehouseId())
                .itemId(transactionDTO.getItemId())
                .itemCode(transactionDTO.getItemCode())
                .itemName(transactionDTO.getItemName())
                .unit(transactionDTO.getUnit())
                .unitBase(transactionDTO.getUnitBase())
                .unitCost(transactionDTO.getUnitCost())
                .totalAmount(transactionDTO.getTotalAmount())
                .description(transactionDTO.getDescription())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(Constants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, PriceListTransactionDTO transactionDTO) {
        // this.setSiteId(transactionDTO.getSiteId());
        // this.setWarehouseId(transactionDTO.getWarehouseId());
        this.setItemId(transactionDTO.getItemId());
        this.setItemCode(transactionDTO.getItemCode());
        this.setItemName(transactionDTO.getItemName());
        this.setUnit(transactionDTO.getUnit());
        this.setUnitBase(transactionDTO.getUnitBase());
        this.setUnitCost(transactionDTO.getUnitCost());
        this.setDescription(transactionDTO.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}
