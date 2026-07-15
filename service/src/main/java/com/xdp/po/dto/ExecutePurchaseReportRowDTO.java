package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Dòng dữ liệu báo cáo thực hiện mua hàng")
public class ExecutePurchaseReportRowDTO {
    @Schema(description = "Ngày hoặc thời điểm order date")
    Instant orderDate;

    @Schema(description = "Mã po code")
    String poCode;

    @Schema(description = "Mã type code")
    String typeCode;

    @Schema(description = "Mã supplier code")
    String supplierCode;

    @Schema(description = "Thông tin currency")
    String currency;

    @Schema(description = "Tỷ lệ exchange rate")
    BigDecimal exchangeRate;

    @Schema(description = "Trạng thái status")
    Integer status;

    @Schema(description = "ID item id")
    Long itemId;

    @Schema(description = "Mã item code")
    String itemCode;

    @Schema(description = "Tên item name")
    String itemName;

    @Schema(description = "ID warehouse id")
    Long warehouseId;

    @Schema(description = "Mã warehouse code")
    String warehouseCode;

    @Schema(description = "Thông tin unit")
    String unit;

    @Schema(description = "Số lượng quantity")
    BigDecimal quantity;

    @Schema(description = "Mã gr header code")
    String grHeaderCode;

    @Schema(description = "ID gr quantity")
    BigDecimal grQuantity;
}
