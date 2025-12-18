package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.projection.PoTransactionProjection;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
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
// Hang hoa trong Chi tiet don dat hang
public class PoTransactionDTO extends BaseTransactionDTO {

    Long id;

    Long checkId;

    String code;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    Long headerId;

    // Code don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    String headerCode;

    // ID tham chieu Giao dich
    Long refId;

    // Ma tham chieu Giao dich
    String refCode;

    // Ma tham chieu cua Phieu
    String refHeaderCode;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site) || Tai san se khong can nha may
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse) || Tai san se khong can kho
    Long warehouseId;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    Long orgId;

    // OrgCode lay ngam theo du lieu cua thang PR_Header
    String orgCode;

    // Don vi tinh
    String unit;

    // Don vi tinh co so
    String unitBase;

    // So luong
    Double quantity;

    // So luong con lai = quantity - quantityReceived
    Double quantityRemain;

    // Don gia
    BigDecimal unitCost;

    // Loai thue
    String taxType;

    // Ty gia thue
    double taxRate;

    // Gia thue
    BigDecimal taxAmount;

    // Tong gia sau thue
    BigDecimal totalAmountAfterTax;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    String description;

    @Builder.Default
    String state = ApplicationConstants.BusinessStatus.OPEN.getValue();

    RemainingInfoDTO remainingInfo;

    List<InfoExchangeDTO> infoExchanges;

    public static PoTransactionDTO toDTO(PoTransactionProjection p) {
        RemainingInfoDTO remaining = RemainingInfoDTO.builder()
                .totalQuantity(p.getTotalQuantity())
                .draftQuantity(p.getDraftQuantity())
                .usedQuantity(p.getUsedQuantity())
                .otherDraftQuantity(p.getOtherDraftQuantity())
                .otherUsedQuantity(p.getOtherUsedQuantity())
                .remainingQuantity(
                        MapUtils.safe(p.getTotalQuantity())
                                - MapUtils.safe(p.getDraftQuantity())
                                - MapUtils.safe(p.getUsedQuantity())
                )
                .build();

        return PoTransactionDTO.builder()
                .id(p.getId())
                .code(p.getCode())
                .headerId(p.getHeaderId())
                .headerCode(p.getHeaderCode())
                .refId(p.getRefId())
                .refCode(p.getRefCode())
                .refHeaderCode(p.getRefHeaderCode())
                .itemId(p.getItemId())
                .itemCode(p.getItemCode())
                .itemName(p.getItemName())
                .siteId(p.getSiteId())
                .warehouseId(p.getWarehouseId())
                .orgId(p.getOrgId())
                .orgCode(p.getOrgCode())
                .unit(p.getUnit())
                .quantity(p.getQuantity())
                .unitCost(p.getUnitCost())
                .taxType(p.getTaxType())
                .taxRate(p.getTaxRate())
                .taxAmount(p.getTaxAmount())
                .totalAmountAfterTax(p.getTotalAmountAfterTax())
                .totalAmount(p.getTotalAmount())
                .description(p.getDescription())
                // Info Audit
                .companyId(p.getCompanyId())
                .createBy(p.getCreateBy())
                .createDate(p.getCreateDate())
                .updateBy(p.getUpdateBy())
                .modifiedDate(p.getModifiedDate())
                .version(p.getVersion())
                .status(p.getStatus())
                .remainingInfo(remaining)
                .build();
    }

    public PoTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode,
            Long itemId, String itemCode, String itemName,
            Long siteId, Long warehouseId, Long orgId, String orgCode,
            String unit, Double quantity, BigDecimal unitCost,
            String taxType, double taxRate, BigDecimal taxAmount,
            BigDecimal totalAmountAfterTax, BigDecimal totalAmount,
            String description, Long companyId, Date createDate,
            String createBy, Date modifiedDate, String updateBy,
            Long version, Integer status, RemainingInfoDTO remainingInfo
    ) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.orgCode = orgCode;
        this.unit = unit;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.totalAmount = totalAmount;
        this.description = description;
        this.remainingInfo = remainingInfo;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public PoTransactionDTO(Long id, String code, Long headerId, String headerCode, Long refId, String refCode, String refHeaderCode,
                            Long itemId, String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId, String orgCode,
                            String unit, Double quantity, BigDecimal unitCost, String taxType, double taxRate,
                            BigDecimal taxAmount, BigDecimal totalAmountAfterTax, BigDecimal totalAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.orgCode = orgCode;
        this.unit = unit;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.totalAmount = totalAmount;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static PoTransactionDTO create(RequestContext context, PoHeaderDTO headerDTO, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        Long id = SnowflakeId.getInstance().nextId();
        return PoTransactionDTO.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .headerId(headerDTO.getId())
                .headerCode(headerDTO.getCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .orgId(dto.getOrgId())
                .orgCode(dto.getOrgCode())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .unitCost(dto.getUnitCost())
                .taxType(dto.getTaxType())
                .taxRate(dto.getTaxRate())
                .taxAmount(amountTransactionDTO.getTaxAmount())
                .totalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax())
                .totalAmount(amountTransactionDTO.getTotalAmount())
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        this.setRefId(dto.getRefId());
        this.setRefCode(dto.getRefCode());
        this.setRefHeaderCode(dto.getRefHeaderCode());
        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
        this.setOrgCode(dto.getOrgCode());
        this.setUnit(dto.getUnit());
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setTaxType(dto.getTaxType());
        this.setTaxRate(dto.getTaxRate());
        this.setTaxAmount(amountTransactionDTO.getTaxAmount());
        this.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        this.setTotalAmount(amountTransactionDTO.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}
