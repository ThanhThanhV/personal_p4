package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.Constants;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.scm_inv.sdk.dto.BaseTransactionDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Dòng chi tiết bảng giá (Price List Transaction) - giá từng mặt hàng trong bảng giá")
// Bang gia
public class PriceListTransactionDTO extends BaseTransactionDTO {

    @Schema(description = "ID duy nhất của dòng chi tiết giá", example = "700001")
    Long id;

    @Schema(description = "ID kiểm tra trùng lặp", example = "100001")
    Long checkId;

    @Schema(description = "ID bảng giá (Price List Header)", example = "600001")
    // ID Bang gia (Lay tu Bang gia trong {h-schema}price_list_header)
    Long headerId;

    @Schema(description = "Mã bảng giá (Price List Header)", example = "PL-2026-001")
    // Ma Bang gia (Lay tu Bang gia trong {h-schema}price_list_header)
    String headerCode;

    // Nha may/Xuong (Lay tu Nha may trong scm_inv_service.site)
    // Long siteId;

    // Kho hang (Lay tu Kho hang trong scm_inv_service.warehouse)
    // Long warehouseId;

    @Schema(description = "ID mặt hàng/vật tư", example = "20001")
    // Hang hoa (Lay tu Hang hoa trong scm_inv_service.item)
    Long itemId;

    @Schema(description = "Mã mặt hàng/vật tư", example = "ITEM-001")
    String itemCode;

    @Schema(description = "Tên mặt hàng/vật tư", example = "Thép cuộn cán nóng")
    String itemName;

    @Schema(description = "Loại mặt hàng", example = "MATERIAL")
    String itemType;

    @Schema(description = "Mã nhóm hàng hóa", example = "GG-001")
    String goodsGroupCode;

    @Schema(description = "Đơn vị tính", example = "KG")
    String unit;

    @Schema(description = "Đơn vị tính cơ sở", example = "KG")
    String unitBase;

    @Schema(description = "Đơn giá trong bảng giá", example = "25000.0")
    Double unitCost;

    @Schema(description = "Diễn giải / ghi chú dòng giá", example = "Giá thép cuộn Q2/2026")
    String description;

    @Schema(description = "Danh sách mã ngoại tệ hỗ trợ")
    Set<String> exchanges;

    public PriceListTransactionDTO(Long id, Long headerId, String headerCode,
                                   Long itemId, String itemCode, String itemName,
                                   String unit, String unitBase, Double unitCost, String description,
                                   Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                                   String updateBy, Long version, Integer status) {
        this.id = id;
        this.headerId = headerId;
        this.headerCode = headerCode;
        // this.siteId = siteId;
        // this.warehouseId = warehouseId;
        this.itemId = itemId;
        this.itemCode = itemCode;
        this.itemName = itemName;
        this.unit = unit;
        this.unitBase = unitBase;
        this.unitCost = unitCost;
        this.description = description;

        // Info Autit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }


    public static PriceListTransactionDTO create(
            RequestContext context,
            PriceListHeaderDTO headerDTO,
            PriceListTransactionDTO transactionDTO
    ) {
        Instant now = context.getRequestTime().toInstant();

        Long id = SnowflakeId.getInstance().nextId();
        return PriceListTransactionDTO.builder()
                .id(Optional.ofNullable(transactionDTO.getId()).orElse(id))
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .headerId(headerDTO.getId())
                .headerCode(headerDTO.getCode())
                //.siteId(transactionDTO.getSiteId())
                //.warehouseId(transactionDTO.getWarehouseId())
                .itemId(transactionDTO.getItemId())
                .itemCode(transactionDTO.getItemCode())
                .itemName(transactionDTO.getItemName())
                .unit(transactionDTO.getUnit())
                .unitBase(transactionDTO.getUnitBase())
                .unitCost(transactionDTO.getUnitCost())
                .totalAmount(transactionDTO.getTotalAmount())
                .description(transactionDTO.getDescription())
                .createDate(now)
                .modifiedDate(now)
                .status(Constants.ENTITY_ACTIVE)
                .isNew(true)
                .build();
    }

    public void update(RequestContext context, PriceListTransactionDTO transactionDTO) {
        Instant now = context.getRequestTime().toInstant();

        // this.setSiteId(transactionDTO.getSiteId());
        // this.setWarehouseId(transactionDTO.getWarehouseId());
        this.setItemId(transactionDTO.getItemId());
        this.setItemCode(transactionDTO.getItemCode());
        this.setItemName(transactionDTO.getItemName());
        this.setUnit(transactionDTO.getUnit());
        this.setUnitBase(transactionDTO.getUnitBase());
        this.setUnitCost(transactionDTO.getUnitCost());
        this.setDescription(transactionDTO.getDescription());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

}
