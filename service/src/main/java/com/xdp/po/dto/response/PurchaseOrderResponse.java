package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.Instant;
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PurchaseOrderResponse {

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant orderDate; // Ngày đặt hàng

    private String orderCode; // Mã đơn đặt hàng
    private String orderType; // Loại đơn đặt hàng
    private String vendorName; // Tên nhà cung cấp
    private String currency; // Loại tiền tệ
    private BigDecimal exchangeRate; // Tỷ giá

    private String itemCode; // Mã hàng hóa vật tư
    private String itemName; // Tên hàng hóa vật tư
    private String warehouseName; // Tên kho
    private String unit; // Đơn vị tính

    private BigDecimal quantity; // Số lượng
    private BigDecimal unitPrice; // Đơn giá
    private BigDecimal amount; // Thành tiền
    private BigDecimal amountAfterConversion; // Thành tiền sau quy đổi

    private BigDecimal taxRate; // Thuế suất
    private BigDecimal taxAmount; // Tiền thuế
    private BigDecimal amountAfterTax; // Thành tiền sau thuế
    private BigDecimal amountAfterTaxConversion; // Thành tiền sau thuế quy đổi

    private String status; // Trạng thái

}
