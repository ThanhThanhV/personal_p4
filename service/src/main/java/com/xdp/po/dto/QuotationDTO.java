package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.time.Instant;
import java.util.List;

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
    Double exchangeRate;

    @Schema(description = "Ngày hết hiệu lực báo giá", example = "2026-06-30T00:00:00+0700")
    // Ngay hieu luc
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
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

    @Schema(description = "ID tiến trình phê duyệt (Process Instance)", example = "123456789")
    Long processInstanceId;

    @Schema(description = "Trạng thái quy trình (OPEN/APPROVED/REJECTED)", example = "OPEN")
    String state;

    @Builder.Default
    @Schema(description = "Danh sách dòng chi tiết báo giá")
    List<QuotationDetailDTO> transactions = new ArrayList<>();

    public QuotationDTO(Long id, String code, String supplier, String currency, Double exchangeRate,
                        Instant expiredDate, Integer leadTime, String paymentTerm, BigDecimal totalAmount,
                        String description, String responsibleId, Long processInstanceId, String state,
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
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;
        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
