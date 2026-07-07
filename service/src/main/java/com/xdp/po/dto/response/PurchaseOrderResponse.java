package com.xdp.po.dto.response;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PurchaseOrderResponse {

    Instant orderDate; // Ngày đặt hàng

    String orderCode; // Mã đơn đặt hàng
    String orderType; // Loại đơn đặt hàng
    String vendorName; // Tên nhà cung cấp
    String currency; // Loại tiền tệ
    BigDecimal exchangeRate; // Tỷ giá

    String itemCode; // Mã hàng hóa vật tư
    String itemName; // Tên hàng hóa vật tư
    String warehouseName; // Tên kho
    String unit; // Đơn vị tính

    BigDecimal quantity; // Số lượng
    BigDecimal unitPrice; // Đơn giá
    BigDecimal amount; // Thành tiền
    BigDecimal amountAfterConversion; // Thành tiền sau quy đổi

    BigDecimal taxRate; // Thuế suất
    BigDecimal taxAmount; // Tiền thuế
    BigDecimal amountAfterTax; // Thành tiền sau thuế
    BigDecimal amountAfterTaxConversion; // Thành tiền sau thuế quy đổi

    private BigDecimal discountPercent; // Phần trăm chiết khấu
    private BigDecimal discount; // Số tiền chiết khấu
    private BigDecimal finalUnitCost; // Đơn giá sau cùng

    private String prHeaderCode; // Mã PR tham chiếu

    String status; // Trạng thái

}
