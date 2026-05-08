package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.projection.PrTransactionProjection;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.po.utils.MapUtils;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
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
@Schema(description = "Dòng chi tiết yêu cầu mua hàng (PR Transaction) - thông tin từng mặt hàng trong yêu cầu mua")
// Hang hoa trong Chi tiet yeu cau mua hang
public class PrTransactionDTO extends BaseTransactionDTO {

    @Schema(description = "ID duy nhất dòng giao dịch", example = "700001")
    Long id;

    @Schema(description = "ID kiểm tra trùng lặp", example = "100001")
    Long checkId;

    @Schema(description = "Mã dòng giao dịch", example = "PR-2026-001_PRT_700001")
    String code;

    @Schema(description = "Loại giao dịch", example = "PURCHASE_REQUISITION")
    String transType;

    @Schema(description = "ID phiếu yêu cầu mua hàng (PR Header)", example = "600001")
    // ID yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    Long headerId;

    @Schema(description = "Mã phiếu yêu cầu mua hàng", example = "PR-2026-001")
    // Ma yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    String headerCode;

    @Schema(description = "Loại phiếu yêu cầu mua hàng", example = "STANDARD")
    // Loai yeu cau mua hang (Lay tu Yeu cau mua hang trong po_service.pr_header)
    String headerType;

    @Schema(description = "ID kho/nhà máy (Site)", example = "1")
    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    Long siteId;

    @Schema(description = "ID kho hàng (Warehouse)", example = "10")
    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    Long warehouseId;

    @Schema(description = "ID mặt hàng/vật tư", example = "20001")
    Long itemId;

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    String itemCode;

    @Schema(description = "Tên mặt hàng/vật tư", example = "Thép cuộn cán nóng")
    String itemName;

    @Schema(description = "Loại mặt hàng", example = "MATERIAL")
    String itemType;

    @Schema(description = "Mã nhóm hàng hóa", example = "GG-001")
    String goodsGroupCode;

    @Schema(description = "ID tổ chức", example = "5")
    Long orgId;

    @Schema(description = "Mã tổ chức", example = "ORG-001")
    String orgCode;

    @Schema(description = "Đơn vị tính", example = "KG")
    String unit;

    @Schema(description = "Đơn vị tính cơ sở", example = "KG")
    String unitBase;

    @Schema(description = "Đơn giá", example = "25000.0")
    Double unitCost;

    @Schema(description = "Số lượng yêu cầu", example = "100.0")
    Double quantity;

    @Schema(description = "Số lượng cơ sở", example = "100.0")
    Double baseQuantity;

    @Schema(description = "Tỷ lệ quy đổi đơn vị", example = "1.0")
    Double rate;

    @Schema(description = "Tổng tiền nguyên tệ", example = "2500000.00")
    // Tong tien nguyen te
    BigDecimal totalAmount;

    @Schema(description = "Tổng tiền bản tệ (totalAmount × exchangeRate)", example = "2500000.00")
    // Tong tien ban te = totalAmount * exchangeRate
    BigDecimal baseAmount;

    @Schema(description = "Ngày dự kiến nhận hàng", example = "2026-05-15T00:00:00+0700")
    // Ngay du kien nhan hang
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date promiseDate;

    @Schema(description = "Diễn giải / ghi chú dòng yêu cầu", example = "Yêu cầu mua thép Q2")
    String description;

    @Builder.Default
    @Schema(description = "Trạng thái dòng (OPEN/CLOSED)", example = "OPEN")
    String state = ApplicationConstants.BusinessStatus.OPEN.getValue();

    @Schema(description = "Dữ liệu mở rộng (key-value)")
    Map<String, Object> data;

    @Schema(description = "Thông tin số lượng còn lại")
    RemainingInfoDTO remainingInfo;

    @Schema(description = "Danh sách thông tin tỷ giá liên quan")
    List<InfoExchangeDTO> infoExchanges;

    public BigDecimal getBaseAmount(Double rate) {
        if (baseAmount == null || rate == null || rate <= 0) {
            return BigDecimal.ZERO;
        }
        return baseAmount.multiply(BigDecimal.valueOf(rate));
    }

    private static RemainingInfoDTO buildRemainingInfo(
            PrTransactionProjection z
    ) {
        Double total = MapUtils.safe(z.getTotalQuantity());
        Double draft = MapUtils.safe(z.getDraftQuantity());
        Double used = MapUtils.safe(z.getUsedQuantity());
        Double otherDraft = MapUtils.safe(z.getOtherDraftQuantity());
        Double otherUsed = MapUtils.safe(z.getOtherUsedQuantity());

        Double remaining = total - (draft + used + otherDraft + otherUsed);
        Double remainingAtOtherDocsTime = (total - otherUsed);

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

    private static RemainingInfoDTO buildRemainingInfoRef(PrTransactionProjection z) {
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

    public static PrTransactionDTO toDTO(PrTransactionProjection z) {
        PrTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfo(z));
        return dto;
    }

    public static PrTransactionDTO toDTORef(PrTransactionProjection z) {
        PrTransactionDTO dto = buildBaseDTO(z);
        dto.setRemainingInfo(buildRemainingInfoRef(z));
        return dto;
    }

    private static PrTransactionDTO buildBaseDTO(
            PrTransactionProjection z
    ) {
        return PrTransactionDTO.builder()
                .id(z.getId())
                .code(z.getCode())
                .headerId(z.getHeaderId())
                .headerCode(z.getHeaderCode())
                .itemId(z.getItemId())
                .itemCode(z.getItemCode())
                .itemName(z.getItemName())
                .siteId(z.getSiteId())
                .warehouseId(z.getWarehouseId())
                .orgId(z.getOrgId())
                .orgCode(z.getOrgCode())
                .unit(z.getUnit())
                .quantity(z.getQuantity())
                .unitCost(z.getUnitCost().doubleValue())
                .totalAmount(z.getTotalAmount())
                .promiseDate(z.getPromiseDate())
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

    // Co Trans Type, State
    public PrTransactionDTO(Long id, String code, Long headerId, String headerCode, String headerType, String transType,
                            Long siteId, Long warehouseId, Long itemId, String itemCode, String itemName, Long orgId,
                            String unit, String unitBase, Double unitCost, Double quantity, BigDecimal totalAmount,
                            BigDecimal baseAmount, Date promiseDate, String description, String state, Map<String, Object> data,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.headerType = headerType;
        this.transType = transType;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.orgId = orgId;
        this.unit = unit;
        this.unitBase = unitBase;
        this.unitCost = unitCost;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.promiseDate = promiseDate;
        this.description = description;
        this.state = state;
        this.data = data;

        // Info Autit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    // Co Trans Type
    public PrTransactionDTO(Long id, String code, Long headerId, String headerCode, String headerType, String transType,
                            Long siteId, Long warehouseId, Long itemId, String itemCode, String itemName, Long orgId,
                            String unit, String unitBase, Double unitCost, Double quantity, BigDecimal totalAmount,
                            BigDecimal baseAmount, Date promiseDate, String description,
                            Long companyId, Date createDate, String createBy, Date modifiedDate,
                            String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.headerId = headerId;
        this.headerCode = headerCode;
        this.headerType = headerType;
        this.transType = transType;
        this.siteId = siteId;
        this.warehouseId = warehouseId;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.orgId = orgId;
        this.unit = unit;
        this.unitBase = unitBase;
        this.unitCost = unitCost;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.promiseDate = promiseDate;
        this.description = description;

        // Info Autit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static PrTransactionDTO create(RequestContext context, PrHeaderDTO headerDTO, PrTransactionDTO dto) {
        Long id = SnowflakeId.getInstance().nextId();
        String code = headerDTO.getCode() + ApplicationConstants.TransactionCode._PRT_.name() + id;
        return PrTransactionDTO.builder()
                .id(Optional.ofNullable(dto.getId()).orElse(id))
                .code(code)
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .headerId(headerDTO.getId())
                .headerCode(headerDTO.getCode())
                .siteId(dto.getSiteId())
                .warehouseId(dto.getWarehouseId())
                .itemId(dto.getItemId())
                .itemCode(dto.getItemCode())
                .itemName(dto.getItemName())
                .unitBase(dto.getUnitBase())
                .unit(dto.getUnit())
                .unitCost(dto.getUnitCost())
                .totalAmount(dto.getTotalAmount())
                .baseAmount(dto.getBaseAmount(headerDTO.getExchangeRate()))
                .quantity(dto.getQuantity())
                .promiseDate(Optional.ofNullable(dto.getPromiseDate()).orElse(context.getRequestTime()))
                .description(dto.getDescription())
                .data(dto.getData())
                .createDate(context.getRequestTime())
                .modifiedDate(context.getRequestTime())
                .status(Constants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, PrHeaderDTO headerDTO, PrTransactionDTO dto) {
        this.setSiteId(dto.getSiteId());
        this.setWarehouseId(dto.getWarehouseId());
        this.setItemId(dto.getItemId());
        this.setItemCode(dto.getItemCode());
        this.setItemName(dto.getItemName());
        this.setUnitBase(dto.getUnitBase());
        this.setUnit(dto.getUnit());
        this.setTotalAmount(dto.getTotalAmount());
        this.setBaseAmount(dto.getBaseAmount(headerDTO.getExchangeRate()));
        this.setUnitCost(dto.getUnitCost());
        this.setQuantity(dto.getQuantity());
        this.setPromiseDate(dto.getPromiseDate());
        this.setDescription(dto.getDescription());

        // Cap nhap Data
        this.data = MapUtils.mergeData(this.data, dto.getData());

        // Audit
        this.setModifiedDate(context.getRequestTime());
        this.setUpdateBy(context.getRequester());
    }

}
