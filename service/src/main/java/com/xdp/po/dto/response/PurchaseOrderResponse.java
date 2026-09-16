package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Dòng kết quả báo cáo đơn mua hàng")
public class PurchaseOrderResponse {

    @Schema(description = "Ngày hoặc thời điểm order date")
    Instant orderDate; // Ngày đặt hàng

    @Schema(description = "Mã order code")
    String orderCode; // Mã đơn đặt hàng

    String orderType; // Loại đơn đặt hàng

    @Schema(description = "Mã nhà cung cấp")
    String vendorCode; // Mã nhà cung cấp

    String vendorName; // Tên nhà cung cấp

    String currency; // Loại tiền tệ

    @Schema(description = "ID exchange rate")
    BigDecimal exchangeRate; // Tỷ giá

    @Schema(description = "Mã item code")
    String itemCode; // Mã hàng hóa vật tư

    String itemName; // Tên hàng hóa vật tư

    String warehouseName; // Tên kho

    String unit; // Đơn vị tính

    @Schema(description = "Số lượng quantity")
    BigDecimal quantity; // Số lượng

    @Schema(description = "ID unit price")
    BigDecimal unitPrice; // Đơn giá

    BigDecimal amount; // Thành tiền

    BigDecimal amountAfterConversion; // Thành tiền sau quy đổi

    @Schema(description = "Tỷ lệ tax rate")
    BigDecimal taxRate; // Thuế suất

    BigDecimal taxAmount; // Tiền thuế

    BigDecimal amountAfterTax; // Thành tiền sau thuế

    BigDecimal amountAfterTaxConversion; // Thành tiền sau thuế quy đổi

    @Schema(description = "ID discount percent")
    private BigDecimal discountPercent; // Phần trăm chiết khấu

    private BigDecimal discount; // Số tiền chiết khấu

    private BigDecimal finalUnitCost; // Đơn giá sau cùng

    @Schema(description = "Mã pr header code")
    private String prHeaderCode; // Mã PR tham chiếu

    @Schema(description = "Trạng thái status")
    String status; // Trạng thái

}
