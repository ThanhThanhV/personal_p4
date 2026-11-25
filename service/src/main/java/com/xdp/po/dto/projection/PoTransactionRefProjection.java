package com.xdp.po.dto.projection;

import io.swagger.v3.oas.annotations.media.Schema;

import com.xdp.po.dto.RemainingInfoDTO;
import com.xdp.po.utils.MapUtils;

import java.math.BigDecimal;
import java.util.Map;

@Schema(description = "Projection dữ liệu PoTransactionRefProjection")
public interface PoTransactionRefProjection {

    @Schema(description = "ID id")
    Long getId();

    @Schema(description = "Mã item code")
    String getItemCode();

    @Schema(description = "ID item id")
    Long getItemId();

    @Schema(description = "ID site code")
    String getSiteCode();

    @Schema(description = "ID site id")
    Long getSiteId();

    @Schema(description = "Mã warehouse code")
    String getWarehouseCode();

    @Schema(description = "ID warehouse id")
    Long getWarehouseId();

    @Schema(description = "ID unit")
    String getUnit();

    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal getUnitCost();

    @Schema(description = "Giá trị tiền total amount")
    BigDecimal getTotalAmount();

    @Schema(description = "Giá trị tiền total amount after tax")
    BigDecimal getTotalAmountAfterTax();

    @Schema(description = "ID tolerance type")
    String getToleranceType();

    @Schema(description = "Tỷ lệ tolerance rate")
    BigDecimal getToleranceRate();

    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal getTaxRate();

    @Schema(description = "Số lượng total quantity")
    BigDecimal getTotalQuantity();

    @Schema(description = "ID draft quantity")
    BigDecimal getDraftQuantity();

    @Schema(description = "Số lượng used quantity")
    BigDecimal getUsedQuantity();

    @Schema(description = "Số lượng max allowed quantity")
    BigDecimal getMaxAllowedQuantity();

    @Schema(description = "Thông tin data")
    String getData();

    Boolean getIsDiscountItem();

    default Map<String, Object> getDataMap() {
        return MapUtils.convertStringToMap(getData());
    }

    default RemainingInfoDTO getRemainingInfo() {
        return new RemainingInfoDTO(
                getTotalQuantity(),
                getDraftQuantity(),
                getUsedQuantity(),
                getMaxAllowedQuantity()
        );
    }

}
