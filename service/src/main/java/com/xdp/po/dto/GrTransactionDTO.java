package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.projection.GrTransactionProjection;
import com.xdp.po.dto.AmountTransactionDTO;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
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
@Schema(description = "Dòng giao dịch phiếu nhập kho (GR Transaction) - chi tiết từng mặt hàng trong phiếu nhập")
// Giao dich trong Phieu nhap kho tu PO (Goods Receipt Header)
public class GrTransactionDTO extends BaseTransactionDTO {

    @Schema(description = "ID duy nhất của dòng giao dịch", example = "700001")
    Long id;

    @Schema(description = "Loại giao dịch", example = "GR")
    String type;

    @Schema(description = "Mã dòng giao dịch", example = "GR-2026-001_GRT_700001")
    String code;

    @Schema(description = "ID phiếu nhập kho (GR Header)", example = "600001")
    Long headerId;

    @Schema(description = "Mã phiếu nhập kho (GR Header)", example = "GR-2026-001")
    String headerCode;

    @Schema(description = "Mã phiếu yêu cầu mua hàng (PR Header)", example = "PR-2026-001")
    String prHeaderCode;

    @Schema(description = "ID dòng giao dịch tham chiếu (PO Transaction)", example = "800001")
    Long refId;

    @Schema(description = "Mã dòng giao dịch tham chiếu", example = "PO-2026-001_POT_800001")
    String refCode;

    @Schema(description = "Mã chứng từ tham chiếu (PO Header)", example = "PO-2026-001")
    String refHeaderCode;

    @Schema(description = "ID mặt hàng/vật tư", example = "20001")
    Long itemId;

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    String itemCode;

    @Schema(description = "Tên mặt hàng/vật tư", example = "Thép cuộn cán nóng")
    String itemName;

    @Schema(description = "Tài khoản kế toán của mặt hàng", example = "152")
    String itemAccountId;

    @Schema(description = "Loại mặt hàng", example = "MATERIAL")
    String itemType;

    @Schema(description = "Mã nhóm hàng hóa", example = "GG-001")
    String goodsGroupCode;

    @Schema(description = "ID kho/nhà máy (Site)", example = "1")
    Long siteId;

    @Schema(description = "ID kho hàng (Warehouse)", example = "10")
    Long warehouseId;

    @Schema(description = "ID tổ chức", example = "5")
    Long orgId;

    @Schema(description = "Đơn vị tính", example = "KG")
    String unit;

    @Schema(description = "Đơn vị tính cơ sở", example = "KG")
    String unitBase;

    @Schema(description = "Vị trí trong kho (kệ/ngăn...)", example = "A1-01")
    String location;

    @Schema(description = "Nhà cung cấp", example = "VENDOR-001")
    String supplier;

    @Schema(description = "Số lượng nhập kho", example = "100.0")
    Double quantity;

    @Schema(description = "Số lượng đã dùng cho hóa đơn", example = "50.0")
    Double invoiceUsedQuantity;

    @Schema(description = "Số lượng đã dùng tại thời điểm hiện tại", example = "50.0")
    Double usedQtyAtTime;

    @Schema(description = "Số lượng còn lại tại thời điểm hiện tại", example = "50.0")
    Double remainQtyAtTime;

    @Schema(description = "Đơn giá vốn", example = "25000.00")
    BigDecimal unitCost;

    @Schema(description = "Loại thuế", example = "VAT")
    String taxType;

    @Schema(description = "Tỷ lệ thuế (%)", example = "10.0")
    Double taxRate;

    @Schema(description = "Tiền thuế", example = "250000.00")
    BigDecimal taxAmount;

    @Schema(description = "Tổng tiền sau thuế", example = "2750000.00")
    BigDecimal totalAmountAfterTax;

    @Schema(description = "Thành tiền (unitCost × quantity)", example = "2500000.00")
    BigDecimal totalAmount;

    @Schema(description = "Diễn giải / ghi chú dòng giao dịch", example = "Nhập kho theo PO #PO-2026-001")
    String description;

    @Schema(description = "Dữ liệu mở rộng (key-value)")
    Map<String, Object> data;

    @Schema(description = "Key định danh dòng giao dịch", example = "GRT-KEY-001")
    String key;

    @Schema(description = "Thông tin dòng PO tham chiếu")
    PoTransactionDTO poInfo;

    @Schema(description = "Thông tin số lượng còn lại (tồn kho khả dụng)")
    RemainingInfoDTO remainingInfo;

    @Schema(description = "Danh sách thông tin tỷ giá liên quan")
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
                .taxType(z.getTaxType())
                .taxRate(z.getTaxRate())
                .taxAmount(z.getTaxAmount())
                .totalAmountAfterTax(z.getTotalAmountAfterTax())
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
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status,
            String taxType, Double taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax,
            RemainingInfoDTO remainingInfo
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
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.remainingInfo = remainingInfo;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode,
                            Long refId, String refCode, String refHeaderCode, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String location, Double quantity, BigDecimal unitCost,
                            BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status,
                            String taxType, Double taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax) {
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
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Co lay PrHeaderCode
    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode, String prHeaderCode,
                            Long refId, String refCode, String refHeaderCode, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String location, Double quantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status, String taxType, Double taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax) {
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
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;
        this.taxRate = taxRate;
        this.taxType = taxType;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Lay thong tin prInfo, poInfo, supplier
    public GrTransactionDTO(Long id, String code, Long headerId, String headerCode, String prHeaderCode,
                            Long refId, String refCode, String refHeaderCode, String supplier, Long itemId,
                            String itemCode, String itemName, Long siteId, Long warehouseId, Long orgId,
                            String unit, String poUnit, String poTaxType, Long poOrgId, String location,
                            Double quantity, Double invoiceUsedQuantity, BigDecimal unitCost, BigDecimal totalAmount, String description,
                            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                            String updateBy, Long version, Integer status,
                            String taxType, Double taxRate, BigDecimal taxAmount, BigDecimal totalAmountAfterTax) {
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
        this.taxType = taxType;
        this.taxRate = taxRate;
        this.taxAmount = taxAmount;
        this.totalAmountAfterTax = totalAmountAfterTax;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static GrTransactionDTO create(RequestContext context, GrHeaderDTO headerDTO, GrTransactionDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        String code = headerDTO.getCode() + ApplicationConstants.TransactionCode._GRT_.name() + id;

        Instant now = context.getRequestTime();

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(Optional.ofNullable(dto.getUnitCost()).orElse(BigDecimal.ZERO))
                .quantity(Optional.ofNullable(dto.getQuantity()).map(BigDecimal::valueOf).orElse(BigDecimal.ZERO))
                .taxType(dto.getTaxType())
                .taxRate(Optional.ofNullable(dto.getTaxRate()).map(BigDecimal::valueOf).orElse(BigDecimal.ZERO))
                .build();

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
                .taxType(dto.getTaxType())
                .taxRate(dto.getTaxRate())
                .taxAmount(amountTransactionDTO.getTaxAmount())
                .totalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax())
                .totalAmount(amountTransactionDTO.getTotalAmount())
                .description(dto.getDescription())
                .data(dto.getData())
                .companyId(context.getCompanyId())
                .createDate(now)
                .modifiedDate(now)
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .status(ApplicationConstants.ENTITY_ACTIVE)
                .version(0L)
                .isNew(true)
                .build();
    }


    public void update(RequestContext context, GrTransactionDTO dto) {
        Instant now = context.getRequestTime();

        AmountTransactionDTO amountTransactionDTO = AmountTransactionDTO.builder()
                .unitCost(Optional.ofNullable(dto.getUnitCost()).orElse(BigDecimal.ZERO))
                .quantity(Optional.ofNullable(dto.getQuantity()).map(BigDecimal::valueOf).orElse(BigDecimal.ZERO))
                .taxType(dto.getTaxType())
                .taxRate(Optional.ofNullable(dto.getTaxRate()).map(BigDecimal::valueOf).orElse(BigDecimal.ZERO))
                .build();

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
        this.setTaxType(dto.getTaxType());
        this.setTaxRate(dto.getTaxRate());
        this.setTaxAmount(amountTransactionDTO.getTaxAmount());
        this.setTotalAmountAfterTax(amountTransactionDTO.getTotalAmountAfterTax());
        this.setTotalAmount(amountTransactionDTO.getTotalAmount());
        this.setDescription(dto.getDescription());

        // Cap nhap Data
        this.data = MapUtils.mergeData(this.data, dto.getData());

        // Audit
        this.setModifiedDate(now);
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
        Instant now = context.getRequestTime();

        // Audit
        this.setModifiedDate(now);
        this.setCreateDate(now);
        this.setUpdateBy(context.getRequester());
        this.setCreateBy(context.getRequester());
    }

}
