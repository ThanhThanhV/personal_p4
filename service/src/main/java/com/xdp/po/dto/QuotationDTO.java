package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Báo giá mua hàng (Quotation) - thông tin chứng từ báo giá từ nhà cung cấp")
// Bao gia mua hang
public class QuotationDTO extends XDPBaseDTO {

    @Schema(description = "ID kiểm tra trùng lặp", example = "100001")
    Long checkId;

    @Schema(description = "Số chứng từ báo giá", example = "QT-2026-001")
    String code;

    @Schema(description = "Nhà cung cấp gửi báo giá", example = "VENDOR-001")
    // Nha cung cap
    String supplier;

    @Schema(description = "Loại tiền tệ", example = "VND")
    // Tien te
    String currency;

    @Schema(description = "Tỷ giá", example = "24500.0")
    // Ty gia
    BigDecimal exchangeRate;

    @Schema(description = "Ngày hết hiệu lực báo giá", example = "2026-06-30T00:00:00+0700")
    // Ngay hieu luc
    Instant expiredDate;

    @Schema(description = "Thời gian giao hàng (ngày)", example = "7")
    // Thoi gian giao hang
    Integer leadTime;

    @Schema(description = "Điều khoản thanh toán (từ danh mục)", example = "NET30")
    // Dieu khoan thanh toan (Lay tu Category Dieu khoan thanh toan)
    String paymentTerm;

    @Schema(description = "Tổng giá trị báo giá", example = "50000000.00")
    BigDecimal totalAmount;

    @Schema(description = "Diễn giải / ghi chú báo giá", example = "Báo giá thép cuộn tháng 5/2026")
    String description;

    @Schema(description = "ID người phụ trách", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi phu trach
    String responsibleId;

    @Schema(description = "Workflow Config")
    @Builder.Default
    Map<String, Object> workflowConfig = new HashMap<>();

    @Builder.Default
    @Schema(description = "Danh sách dòng chi tiết báo giá")
    List<QuotationDetailDTO> transactions = new ArrayList<>();

    public void buildConfigWorkflow() {
        if (workflowConfig == null) {
            workflowConfig = new HashMap<>();
        }
        workflowConfig.put("refApp", ApplicationConstants.Application.SCM_PO_SERVICE.getValue());
        workflowConfig.put("refEntity", ApplicationConstants.Entity.quotation.getValue());
        workflowConfig.put("refType", ApplicationConstants.WorkflowRootType.QUOTATION.name());
        workflowConfig.put("refId", getId());
    }

    public QuotationDTO(Long id, String code, String supplier, String currency, BigDecimal exchangeRate,
                        Instant expiredDate, Integer leadTime, String paymentTerm, BigDecimal totalAmount,
                        String description, String responsibleId,
                        Long companyId, Instant createDate, String createBy, Instant modifiedDate,
                        String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.supplier = supplier;
        this.currency = currency;
        this.exchangeRate = exchangeRate;
        this.expiredDate = expiredDate;
        this.leadTime = leadTime;
        this.paymentTerm = paymentTerm;
        this.totalAmount = totalAmount;
        this.description = description;
        this.responsibleId = responsibleId;
        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
