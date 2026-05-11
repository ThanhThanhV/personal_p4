package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import com.xdp.scm_inv.sdk.dto.InfoExchangeDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Dòng chi tiết báo giá (Quotation Detail) - thông tin từng mặt hàng trong báo giá")
// Bao gia chi tiet mua hang
public class QuotationDetailDTO extends BaseTransactionDTO {

    @Schema(description = "ID duy nhất dòng báo giá", example = "700001")
    Long id;

    @Schema(description = "ID chứng từ báo giá cha", example = "600001")
    Long quotationId;

    @Schema(description = "ID mặt hàng/vật tư", example = "20001")
    Long itemId;

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    String itemCode;

    @Schema(description = "Tên mặt hàng/vật tư", example = "Thép cuộn cán nóng")
    String itemName;

    @Schema(description = "Loại mặt hàng", example = "MATERIAL")
    String itemType;

    @Schema(description = "Đơn vị tính cơ sở", example = "KG")
    String unitBase;

    @Schema(description = "Đơn vị tính", example = "KG")
    // Don vi tinh
    String unit;

    @Schema(description = "Số lượng báo giá", example = "100.0")
    Double quantity;

    @Schema(description = "Số lượng cơ sở", example = "100.0")
    Double baseQuantity;

    @Schema(description = "Tỷ lệ quy đổi đơn vị", example = "1.0")
    Double rate;

    @Schema(description = "Đơn giá báo giá", example = "25000.00")
    BigDecimal unitCost;

    @Schema(description = "Tiền thuế", example = "2500.00")
    BigDecimal tax;

    @Schema(description = "Tiền chiết khấu", example = "1000.00")
    BigDecimal discount;

    @Schema(description = "Giá ròng (sau chiết khấu, trước thuế)", example = "24000.00")
    BigDecimal netPrice;

    @Schema(description = "Thành tiền (quantity × unitCost)", example = "2500000.00")
    BigDecimal totalAmount;

    @Schema(description = "Diễn giải / ghi chú dòng báo giá", example = "Thép cuộn theo báo giá tháng 5")
    String description;

    @Builder.Default
    @Schema(description = "Danh sách thông tin tỷ giá liên quan")
    List<InfoExchangeDTO> infoExchanges = new ArrayList<>();

    public QuotationDetailDTO(Long id, Long quotationId, Long itemId, String itemCode, String unit, Double quantity,
                              BigDecimal unitCost, BigDecimal tax, BigDecimal discount, BigDecimal netPrice, BigDecimal totalAmount,
                              String description, Long companyId, Instant createDate, String createBy, Instant modifiedDate,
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
        Instant now = context.getRequestTime().toInstant();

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
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, QuotationDetailDTO dto) {
        Instant now = context.getRequestTime().toInstant();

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
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

}
