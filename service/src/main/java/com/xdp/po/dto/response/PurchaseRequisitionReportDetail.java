package com.xdp.po.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PurchaseRequisitionReportDetail {
    private String itemCode; // Mã hàng hóa vật tư
    private String itemName; // Tên hàng hóa vật tư
    private String warehouseName; // Tên kho hàng
    private String unit; // Đơn vị tính
    private BigDecimal quantity; // số lượng
    private BigDecimal unitPrice; // đơn giá
    private BigDecimal amount; // thành tiền
    private String referenceCode; // po tham chiếu
}
