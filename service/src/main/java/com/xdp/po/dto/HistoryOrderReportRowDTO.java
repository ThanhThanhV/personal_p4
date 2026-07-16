package com.xdp.po.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Dòng dữ liệu báo cáo lịch sử mua hàng")
public class HistoryOrderReportRowDTO {
    @Schema(description = "Ngày hoặc thời điểm order date")
    Instant orderDate;

    @Schema(description = "Mã order code")
    String orderCode;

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

    @Schema(description = "Giá trị tiền unit cost")
    BigDecimal unitCost;

    @Schema(description = "ID total amount")
    BigDecimal totalAmount;

    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal taxRate;

    @Schema(description = "Giá trị tiền tax amount")
    BigDecimal taxAmount;

    @Schema(description = "Giá trị tiền total amount after tax")
    BigDecimal totalAmountAfterTax;

    @Schema(description = "Tỷ lệ discount percent")
    BigDecimal discountPercent;

    @Schema(description = "Thông tin discount")
    BigDecimal discount;

    @Schema(description = "Giá trị tiền final unit cost")
    BigDecimal finalUnitCost;

    @Schema(description = "Mã ref header code")
    String refHeaderCode;
}
