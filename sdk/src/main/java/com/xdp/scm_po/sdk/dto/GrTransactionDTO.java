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
// Giao dich trong Phieu nhap kho tu PO (Goods Receipt Header)
public class GrTransactionDTO extends BaseTransactionDTO {

    Long id;

    String type;

    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    Long grHeaderId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    String grHeaderCode;

    // Ma yeu cau mua hang
    String prHeaderCode;

    Date grHeaderDocumentDate;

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

    String taxType;

    Long orgId;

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

    List<InfoExchangeDTO> infoExchanges;

    public GrTransactionDTO(Long id, String code, Long grHeaderId, String grHeaderCode,
                            Long refId, String refCode, String refHeaderCode, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId,
                            String unit, String location, Double poQuantity,
                            Double poQuantityReceived, Double invQuantityReceived, Double invoiceQuantityReceived,
                            Double quantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.grHeaderId = grHeaderId;
        this.grHeaderCode = grHeaderCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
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

    public GrTransactionDTO(Long id, String code, Long grHeaderId, String grHeaderCode, String prHeaderCode,
                            Long refId, String refCode, String refHeaderCode, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId,
                            String unit, String taxType, Long orgId, String location, Double poQuantity,
                            Double poQuantityReceived, Double invQuantityReceived, Double invoiceQuantityReceived,
                            Double quantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.grHeaderId = grHeaderId;
        this.grHeaderCode = grHeaderCode;
        this.prHeaderCode = prHeaderCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.unit = unit;
        this.taxType = taxType;
        this.orgId = orgId;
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

    public static GrTransactionDTO create(RequestContext context, GrHeaderDTO headerDTO, GrTransactionDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        return GrTransactionDTO.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .grHeaderId(headerDTO.getId())
                .grHeaderCode(headerDTO.getCode())
                .refId(dto.getRefId())
                .refCode(dto.getRefCode())
                .refHeaderCode(dto.getRefHeaderCode())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .unit(dto.getUnit())
                .location(dto.getLocation())
                .quantity(dto.getQuantity())
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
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


    public void update(RequestContext context, GrTransactionDTO dto) {
        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
        this.setItemName(dto.getItemName());
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setUnit(dto.getUnit());
        this.setLocation(dto.getLocation());
        this.setQuantity(dto.getQuantity());
        this.setUnitCost(dto.getUnitCost());
        this.setTotalAmount(dto.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}
