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
// Giao dich trong Phieu nhap kho tu PO (Goods Receipt Header)
public class GrTransactionDTO extends XDPBaseDTO {

    String type;

    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    Long grHeaderId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    String grHeaderCode;

    Date grHeaderDocumentDate;

    // ID don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    Long poHeaderId;

    // Ma don dat hang (Lay tu Yeu cau mua hang trong po_service.po_header)
    String poHeaderCode;

    // ID chi tiet giao dich don dat hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.po_transaction)
    Long poTransactionId;

    // Ma chi tiet giao dich don dat hang (Lay tu Chi tiet Yeu cau mua hang trong po_service.po_transaction)
    String poTransactionCode;

    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    Long itemId;

    // Ma Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemCode;

    // Ten Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemName;

    // Tai khoan cua Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    String itemAccountId;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    // Don vi tinh
    String unit;

    // Vi tri trong kho (Ke...)
    String location;

    // So luong da ghi nhan o kho
    Double invQuantityReceived;

    // So luong da ghi nhan o hoa don
    Double invoiceQuantityReceived;

    // So luong dat trong PO
    Double poQuantity;

    // So luong da nhan cua PO
    Double poQuantityReceived;

    String poTaxType;

    Long poOrgId;

    // So luong
    Double quantity;

    // Don gia
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    String description;

    String key;

    // Gan vao cho thang Kho dung = code gr
    String refCode;

    // Gan vao cho thang Kho dung = id gr
    Long refId;

    List<InfoExchangeDTO> infoExchanges;

    public GrTransactionDTO(Long id, String code, Long grHeaderId, String grHeaderCode, Long poHeaderId, String poHeaderCode,
                            Long poTransactionId, String poTransactionCode, Long itemId, String itemCode, String itemName, Long siteId, Long warehouseId,
                            String unit, String location, Double poQuantity, Double poQuantityReceived, Double invQuantityReceived, Double invoiceQuantityReceived,
                            Double quantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.grHeaderId = grHeaderId;
        this.grHeaderCode = grHeaderCode;
        this.poHeaderId = poHeaderId;
        this.poHeaderCode = poHeaderCode;
        this.poTransactionId = poTransactionId;
        this.poTransactionCode = poTransactionCode;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.unit = unit;
        this.location = location;
        this.poQuantity = poQuantity;
        this.poQuantityReceived = poQuantityReceived;
        this.invQuantityReceived = invQuantityReceived;
        this.invoiceQuantityReceived = invoiceQuantityReceived;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public GrTransactionDTO(Long id, String code, Long grHeaderId, String grHeaderCode, Date grHeaderDocumentDate,
                            Long poHeaderId, String poHeaderCode, Long poTransactionId, String poTransactionCode,
                            Long itemId, String itemCode, String itemName, Long siteId, Long warehouseId,
                            String unit, String location, Double poQuantity, Double poQuantityReceived,
                            String poTaxType, Long poOrgId, Double invQuantityReceived, Double invoiceQuantityReceived,
                            Double quantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.grHeaderId = grHeaderId;
        this.grHeaderCode = grHeaderCode;
        this.grHeaderDocumentDate = grHeaderDocumentDate;
        this.poHeaderId = poHeaderId;
        this.poHeaderCode = poHeaderCode;
        this.poTransactionId = poTransactionId;
        this.poTransactionCode = poTransactionCode;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.unit = unit;
        this.location = location;
        this.poQuantity = poQuantity;
        this.poQuantityReceived = poQuantityReceived;
        this.poTaxType = poTaxType;
        this.poOrgId = poOrgId;
        this.invQuantityReceived = invQuantityReceived;
        this.invoiceQuantityReceived = invoiceQuantityReceived;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
