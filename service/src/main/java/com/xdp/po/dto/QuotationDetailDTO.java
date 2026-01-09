package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Bao gia chi tiet mua hang
public class QuotationDetailDTO extends BaseTransactionDTO {

    Long id;

    Long quotationId;

    Long itemId;

    String itemCode;

    String itemName;

    String itemType;

    String unitBase;

    // Don vi tinh
    String unit;

    Double quantity;

    Double baseQuantity;

    Double rate;

    BigDecimal unitCost;

    BigDecimal tax;

    BigDecimal discount;

    BigDecimal netPrice;

    BigDecimal totalAmount;

    String description;

    @Builder.Default
    List<InfoExchangeDTO> infoExchanges = new ArrayList<>();

    public QuotationDetailDTO(Long id, Long quotationId, Long itemId, String itemCode, String unit, Double quantity,
                              BigDecimal unitCost, BigDecimal tax, BigDecimal discount, BigDecimal netPrice, BigDecimal totalAmount,
                              String description, Long companyId, Date createDate, String createBy, Date modifiedDate,
                              String updateBy, Long version, Integer status) {
        this.id = id;
        this.quotationId = quotationId;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.unit = unit;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.tax = tax;
        this.discount = discount;
        this.netPrice = netPrice;
        this.totalAmount = totalAmount;
        this.description = description;

        // Info Autit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public BigDecimal getTotalAmount() {
        BigDecimal quantity = Optional.ofNullable(this.getQuantity())
                .map(BigDecimal::valueOf)
                .orElse(BigDecimal.ZERO);

        BigDecimal unitCost = Optional.ofNullable(this.getUnitCost()).orElse(BigDecimal.ZERO);
        return quantity.multiply(unitCost);
    }

    public static QuotationDetailDTO create(RequestContext context, QuotationDTO quotationDTO, QuotationDetailDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return QuotationDetailDTO.builder()
                .id(Optional.ofNullable(dto.getId()).orElse(id))
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .quotationId(quotationDTO.getId())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .unitCost(dto.getUnitCost())
                .tax(dto.getTax())
                .discount(dto.getDiscount())
                .netPrice(dto.getNetPrice())
                .totalAmount(dto.getTotalAmount())
                .description(dto.getDescription())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(Constants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, QuotationDetailDTO dto) {
        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
        this.setUnit(dto.getUnit());
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setTax(dto.getTax());
        this.setDiscount(dto.getDiscount());
        this.setNetPrice(dto.getNetPrice());
        this.setTotalAmount(dto.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}
