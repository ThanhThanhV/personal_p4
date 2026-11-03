package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.po.utils.MapUtils;

import java.math.BigDecimal;
import java.util.Map;

@Schema(description = "Projection dữ liệu BaseTransactionInfo")
public interface BaseTransactionInfo {

    @Schema(description = "ID id")
    Long getId();

    @Schema(description = "Mã code")
    String getCode();

    @Schema(description = "ID header id")
    Long getHeaderId();

    @Schema(description = "ID header code")
    String getHeaderCode();

    /* Info Item */
    @Schema(description = "Mã item code")
    String getItemCode();

    @Schema(description = "ID item id")
    Long getItemId();

    @Schema(description = "Tên item name")
    String getItemName();

    @Schema(description = "ID site code")
    String getSiteCode();

    @Schema(description = "ID site id")
    Long getSiteId();

    @Schema(description = "Mã warehouse code")
    String getWarehouseCode();

    @Schema(description = "ID warehouse id")
    Long getWarehouseId();

    @Schema(description = "ID org id")
    Long getOrgId();

    @Schema(description = "Mã org code")
    String getOrgCode();

    @Schema(description = "Thông tin unit")
    String getUnit();

    @Schema(description = "Ngày hoặc thời điểm location")
    String getLocation();

    @Schema(description = "ID quantity")
    BigDecimal getQuantity();

    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal getUnitCost();

    @Schema(description = "Phần trăm chiết khấu")
    BigDecimal getDiscountPercent();

    @Schema(description = "Số tiền chiết khấu")
    BigDecimal getDiscount();

    @Schema(description = "Đơn giá sau cùng (sau chiết khấu)")
    BigDecimal getFinalUnitCost();

    @Schema(description = "Thông tin tax type")
    String getTaxType();

    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal getTaxRate();

    @Schema(description = "ID tax amount")
    BigDecimal getTaxAmount();

    @Schema(description = "Giá trị tiền total amount after tax")
    BigDecimal getTotalAmountAfterTax();

    @Schema(description = "Giá trị tiền total amount")
    BigDecimal getTotalAmount();

    @Schema(description = "Ngày hoặc thời điểm description")
    String getDescription();

    @Schema(description = "ID data")
    String getData();

    Boolean getIsDiscountItem();

    default Map<String, Object> getDataMap() {
        return MapUtils.convertStringToMap(getData());
    }

}

