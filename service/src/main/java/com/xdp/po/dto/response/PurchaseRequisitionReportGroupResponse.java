package com.xdp.po.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Nhóm kết quả báo cáo yêu cầu mua hàng")
public class PurchaseRequisitionReportGroupResponse {
    @Schema(description = "Mã request code")
    private String requestCode; // Mã yêu cầu

    private Instant requestDate; // Ngày yêu cầu

    private String requester; // Người yêu cầu

    private String requestOrg; // Bộ phận yêu cầu

    private String requestType; // Loại yêu cầu

    private String status; // Trạng thái

    private List<PurchaseRequisitionReportDetail> details = new ArrayList<>(); // Danh sách hàng hóa vật tư
}
