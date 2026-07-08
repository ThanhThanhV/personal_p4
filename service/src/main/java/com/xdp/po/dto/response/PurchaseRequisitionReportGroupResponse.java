package com.xdp.po.dto.response;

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
public class PurchaseRequisitionReportGroupResponse {
    private String requestCode; // Mã yêu cầu
    private Instant requestDate; // Ngày yêu cầu
    private String requester; // Người yêu cầu
    private String requestOrg; // Bộ phận yêu cầu
    private String requestType; // Loại yêu cầu
    private String status; // Trạng thái
    private List<PurchaseRequisitionReportDetail> details = new ArrayList<>(); // Danh sách hàng hóa vật tư
}
