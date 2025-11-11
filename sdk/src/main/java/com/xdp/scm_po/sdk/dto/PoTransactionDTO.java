package com.xdp.scm_po.sdk.dto;

import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
// Hang hoa trong Chi tiet don dat hang
public class PoTransactionDTO extends XDPBaseDTO {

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

    public PoTransactionDTO(Long id, String code, Long poHeaderId, String poHeaderCode, String prCode, Long prHeaderId,
                            Long prTransactionId, String prTransactionCode, Long itemId, String itemName, Long siteId,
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

}
