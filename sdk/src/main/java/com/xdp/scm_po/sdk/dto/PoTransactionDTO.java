package com.xdp.scm_po.sdk.dto;

import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.md.sdk.utils.ApplicationConstants;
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
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong Chi tiet don dat hang
public class PoTransactionDTO extends BaseTransactionDTO {

    Long id;

    Long checkId;

    String code;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    Long poHeaderId;

    // Code don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    String poHeaderCode;

    // Ngay dat hang
    Date poHeaderOrderDate;

    // Ma yeu cau mua hang
    String prCode;

    // ID yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    Long prHeaderId;

    // ID chi tiet yeu cau mua hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.pr_transaction)
    Long prTransactionId;

    // Ma chi tiet yeu cau mua hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.pr_transaction)
    String prTransactionCode;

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

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    // OrgId lay ngam theo du lieu cua thang PR_Header
    Long orgId;

    // Don vi tinh
    String unit;

    // So luong
    Double quantity;

    // So luong da nhan
    Double grQuantityReceived;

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

    List<InfoExchangeDTO> infoExchanges;

    public PoTransactionDTO(Long id, String code, Long poHeaderId, String poHeaderCode,
                            String prCode, Long prHeaderId, Long prTransactionId, String prTransactionCode,
                            Long refId, String refCode, String refHeaderCode, Long itemId, String itemName, Long siteId,
                            Long warehouseId, String unit, Double quantity, Double grQuantityReceived, BigDecimal unitCost,
                            String taxType, double taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
                            BigDecimal totalAmount, String description, Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.poHeaderId = poHeaderId;
        this.poHeaderCode = poHeaderCode;
        this.prCode = prCode;
        this.prHeaderId = prHeaderId;
        this.prTransactionId = prTransactionId;
        this.prTransactionCode = prTransactionCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.unit = unit;
        this.quantity = quantity;
        this.grQuantityReceived = grQuantityReceived;
        this.quantityRemain = (quantity != null ? quantity : 0.0) - (grQuantityReceived != null ? grQuantityReceived : 0.0);
        this.unitCost = unitCost;
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.totalAmount = totalAmount;
        this.description = description;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static PoTransactionDTO create(RequestContext context, Long poHeaderId, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        Long id = SnowflakeId.getInstance().nextId();
        return PoTransactionDTO.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .poHeaderId(poHeaderId)
                .prCode(dto.getPrCode())
                .prHeaderId(dto.getPrHeaderId())
                .prTransactionId(dto.getPrTransactionId())
                .prTransactionCode(dto.getPrTransactionCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemId(dto.getItemId())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .orgId(dto.getOrgId())
                .unit(dto.getUnit())
                .quantity(dto.getQuantity())
                .grQuantityReceived(dto.getGrQuantityReceived())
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
                .build();
    }

    public void update(RequestContext context, PoTransactionDTO dto) {
        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(dto.getUnitCost())
                .quantity(BigDecimal.valueOf(dto.getQuantity()))
                .taxRate(BigDecimal.valueOf(dto.getTaxRate()))
                .build();

        this.setItemId(dto.getItemId());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setOrgId(dto.getOrgId());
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
