package com.xdp.po.dto.response.report;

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
@Schema(description = "Kết quả báo cáo yêu cầu mua hàng")
public class PurchaseRequisitionReportResponse {

    @Schema(description = "Ngày hoặc thời điểm request date")
    Instant requestDate; // Ngày yêu cầu

    @Schema(description = "Thông tin requester")
    String requester; // Người yêu cầu

    @Schema(description = "Thông tin request org")
    String requestOrg; // Đơn vị yêu cầu

    @Schema(description = "ID request code")
    String requestCode; // Mã yêu cầu

    @Schema(description = "Thông tin request type")
    String requestType; // Loại yêu cầu

    @Schema(description = "Mã item code")
    String itemCode; // Mã hàng hóa vật tư

    @Schema(description = "Tên item name")
    String itemName; // Tên hàng hóa vật tư

    @Schema(description = "ID warehouse name")
    String warehouseName; // Tên kho hàng

    @Schema(description = "Thông tin unit")
    String unit; // Đơn vị tính

    @Schema(description = "Số lượng quantity")
    BigDecimal quantity; // số lượng

    @Schema(description = "Giá trị tiền unit price")
    BigDecimal unitPrice; // đơn giá

    @Schema(description = "ID amount")
    BigDecimal amount; // thành tiền

    @Schema(description = "Mã reference code")
    String referenceCode; // po tham chiếu

    @Schema(description = "Trạng thái status")
    String status; // trạng thái

}
