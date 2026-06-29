package com.xdp.po.dto.response.report;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;
import java.time.Instant;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PurchaseRequisitionReportResponse {

    Instant requestDate; // Ngày yêu cầu

    String requester; // Người yêu cầu

    String requestOrg; // Đơn vị yêu cầu

    String requestCode; // Mã yêu cầu

    String requestType; // Loại yêu cầu

    String itemCode; // Mã hàng hóa vật tư

    String itemName; // Tên hàng hóa vật tư

    String warehouseName; // Tên kho hàng

    String unit; // Đơn vị tính

    BigDecimal quantity; // số lượng

    BigDecimal unitPrice; // đơn giá

    BigDecimal amount; // thành tiền

    String referenceCode; // po tham chiếu

    String status; // trạng thái

}
