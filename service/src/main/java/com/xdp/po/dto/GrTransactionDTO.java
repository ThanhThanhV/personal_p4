package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.projection.GrTransactionProjection;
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
import java.util.Map;
import java.util.Optional;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
// Giao dich trong Phieu nhap kho tu PO (Goods Receipt Header)
public class GrTransactionDTO extends BaseTransactionDTO {

    Long id;

    String type;

    String code;

    // ID phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    Long headerId;

    // Ma phieu nhap kho PO (Lay tu Yeu cau mua hang trong po_service.gr_header)
    String headerCode;

    // Ma yeu cau mua hang
    String prHeaderCode;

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

    String itemType;

    String goodsGroupCode;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    Long orgId;

    // Don vi tinh
    String unit;

    // Don vi tinh co so
    String unitBase;

    // Vi tri trong kho (Ke...)
    String location;

    // Nha cung cap (PO)
    String supplier;

    // So luong
    Double quantity;

    // So luong da dung
    Double invoiceUsedQuantity;

    // So luong da dung tai thoi diem
    Double usedQtyAtTime;

    // So luong con lai tai thoi diem
    Double remainQtyAtTime;

    // Don gia
    BigDecimal unitCost;

    // Thanh tien = unitCost * quantity
    BigDecimal totalAmount;

    String description;

    Map<String, Object> data;

    String key;

    PoTransactionDTO poInfo;

    RemainingInfoDTO remainingInfo;

    List<InfoExchangeDTO> infoExchanges;

    private static RemainingInfoDTO buildRemainingInfo(GrTransactionProjection z) {
        Double total = MapUtils.safe(z.getTotalQuantity());
        Double draft = MapUtils.safe(z.getDraftQuantity());
        Double used = MapUtils.safe(z.getUsedQuantity());
        Double otherDraft = MapUtils.safe(z.getOtherDraftQuantity());
        Double otherUsed = MapUtils.safe(z.getOtherUsedQuantity());

        Double remaining = total - (draft + used + otherDraft + otherUsed);
        Double remainingAtOtherDocsTime = total - otherUsed;

        return RemainingInfoDTO.builder()
                .totalQuantity(total)
                .draftQuantity(draft)
                .usedQuantity(used)
                .otherDraftQuantity(otherDraft)
                .otherUsedQuantity(otherUsed)
                .remainingQuantity(remaining)
                .otherRemainQuantity(remainingAtOtherDocsTime)
                .build();
    }

    private static RemainingInfoDTO buildRemainingInfoRef(GrTransactionProjection z) {
        Double total = MapUtils.safe(z.getTotalQuantity());
        Double used = MapUtils.safe(z.getUsedQuantity());
        Double remaining = total - used;

        return RemainingInfoDTO.builder()
                .totalQuantity(total)
                .usedQuantity(used)
                .remainingQuantity(remaining)
                .otherRemainQuantity(remaining)
                .build();
    }

    public static GrTransactionDTO toDTO(GrTransactionProjection z) {
        GrTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfo(z));
        return dto;
    }

    public static GrTransactionDTO toDTORef(GrTransactionProjection z) {
        GrTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfoRef(z));
        return dto;
    }

    private static GrTransactionDTO buildBaseDTO(
            GrTransactionProjection z
    ) {
        return GrTransactionDTO.builder()
                .id(z.getId())
                .code(z.getCode())
                .headerId(z.getHeaderId())
                .headerCode(z.getHeaderCode())
                .refId(z.getRefId())
                .refCode(z.getRefCode())
                .refHeaderCode(z.getRefHeaderCode())
                .itemId(z.getItemId())
                .itemCode(z.getItemCode())
                .itemName(z.getItemName())
                .siteId(z.getSiteId())
                .warehouseId(z.getWarehouseId())
                .orgId(z.getOrgId())
                .unit(z.getUnit())
                .location(z.getLocation())
                .quantity(z.getQuantity())
                .usedQtyAtTime(z.getUsedQtyAtTime())
                .remainQtyAtTime(z.getRemainQtyAtTime())
                .unitCost(z.getUnitCost())
                .totalAmount(z.getTotalAmount())
                .description(z.getDescription())
                // Info Audit
                .companyId(z.getCompanyId())
                .createBy(z.getCreateBy())
                .createDate(z.getCreateDate())
                .updateBy(z.getUpdateBy())
                .modifiedDate(z.getModifiedDate())
                .version(z.getVersion())
                .status(z.getStatus())
                .build();
    }

    // Co thong tin Remaining
    public GrTransactionDTO(
            Long id, String code, Long headerId, String headerCode,
            Long refId, String refCode, String refHeaderCode, Long itemId,
            String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId,
            String unit, String location, Double quantity, BigDecimal unitCost,
            BigDecimal totalAmount, String description,
            Long companyId, Date createDate, String createBy, Date modifiedDate,
            String updateBy, Long version, Integer status, RemainingInfoDTO remainingInfo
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
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        this.remainingInfo = remainingInfo;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String location, Double quantity, BigDecimal unitCost,
                            BigDecimal totalAmount, String description,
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
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Co lay PrHeaderCode
    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode, String prHeaderCode,
                            Long refId, String refCode, String refHeaderCode, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String location, Double quantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.prHeaderCode = prHeaderCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Lay thong tin prInfo, poInfo, supplier
    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode, String prHeaderCode,
                            Long refId, String refCode, String refHeaderCode, String supplier, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String poUnit, String poTaxType, Long poOrgId, String location,
                            Double quantity, Double invoiceUsedQuantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        // Pr Info
        PrTransactionDTO prInfo = PrTransactionDTO.builder().build();
        prInfo.setHeaderCode(prHeaderCode);

        // Po Info
        PoTransactionDTO poInfo = PoTransactionDTO.builder().build();
        poInfo.setOrgId(poOrgId);
        poInfo.setTaxType(poTaxType);
        poInfo.setUnit(poUnit);

        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.prHeaderCode = prHeaderCode;
        this.refId = refId;
        this.refCode = refCode;
        this.refHeaderCode = refHeaderCode;
        this.supplier = supplier;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.orgId = orgId;
        this.unit = unit;
        this.location = location;
        this.quantity = quantity;
        this.invoiceUsedQuantity = invoiceUsedQuantity;
        this.unitCost = unitCost;
        this.totalAmount = totalAmount;
        this.description = description;
        this.poInfo = poInfo;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static GrTransactionDTO create(RequestContext context, GrHeaderDTO headerDTO, GrTransactionDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        String code = headerDTO.getCode() + ApplicationConstants.TransactionCode._GRT_.name() + id;

        return GrTransactionDTO.builder()
                .id(id)
                .code(code)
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
                .unit(dto.getUnit())
                .location(dto.getLocation())
                .quantity(dto.getQuantity())
                .usedQtyAtTime(dto.getUsedQtyAtTime())
                .remainQtyAtTime(dto.getRemainQtyAtTime())
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
                .description(dto.getDescription())
                .data(dto.getData())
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
        this.setOrgId(dto.getOrgId());
        this.setUnit(dto.getUnit());
        this.setLocation(dto.getLocation());
        this.setQuantity(dto.getQuantity());
        this.setUsedQtyAtTime(dto.getUsedQtyAtTime());
        this.setRemainQtyAtTime(dto.getRemainQtyAtTime());
        this.setUnitCost(dto.getUnitCost());
        this.setTotalAmount(dto.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Cap nhap Data
        this.data = MapUtils.mergeData(this.data, dto.getData());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

    public BigDecimal updateAmount(GrTransactionDTO dto) {
        BigDecimal quantity = Optional.ofNullable(dto.getQuantity())
                .map(BigDecimal::valueOf)
                .orElse(BigDecimal.ZERO);

        BigDecimal unitCost = Optional.ofNullable(dto.getUnitCost())
                .orElse(BigDecimal.ZERO);

        BigDecimal amount = quantity.multiply(unitCost);
        dto.setTotalAmount(amount);

        return amount;
    }

    public void updateAudit(RequestContext context) {
        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setCreateDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
        this.setCreateBy(context.getRequester());
    }

}
