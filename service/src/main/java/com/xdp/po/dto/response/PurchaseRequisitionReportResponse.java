package com.xdp.po.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PurchaseRequisitionReportResponse {

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant requestDate; // Ngày yêu cầu

    private String requester; // Người yêu cầu
    private String requestOrg; // Đơn vị yêu cầu
    private String requestCode; // Mã yêu cầu
    private String requestType; // Loại yêu cầu
    private String itemCode; // Mã hàng hóa vật tư
    private String itemName; // Tên hàng hóa vật tư
    private String warehouseName; // Tên kho hàng
    private String unit; // Đơn vị tính
    private BigDecimal quantity; // số lượng
    private BigDecimal unitPrice; // đơn giá
    private BigDecimal amount; // thành tiền
    private String referenceCode; // po tham chiếu
    private String status; // trạng thái

}
