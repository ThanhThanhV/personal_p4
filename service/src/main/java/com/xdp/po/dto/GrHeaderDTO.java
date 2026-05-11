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
import java.time.Instant;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Phiếu nhập kho từ PO (Goods Receipt Header) - thông tin chứng từ nhập kho")
// Phieu nhap kho tu PO (Goods Receipt Header)
public class GrHeaderDTO extends XDPBaseDTO {

    @Schema(description = "Số chứng từ phiếu nhập kho", example = "GR-2026-001")
    String code;

    @Schema(description = "Tên/mô tả phiếu nhập kho", example = "Phiếu nhập kho tháng 5/2026")
    String name;

    @Schema(description = "Loại giao dịch IN/OUT", example = "IN")
    String type;

    @Schema(description = "Nhà cung cấp", example = "VENDOR-001")
    String supplier;

    @Schema(description = "Số hợp đồng tham chiếu", example = "HD-2026-001")
    String contractNo;

    @Schema(description = "Mã chứng từ tham chiếu", example = "PO-2026-001")
    String refCode;

    @Schema(description = "Loại chứng từ tham chiếu", example = "PO")
    String refType;

    @Schema(description = "Mã loại giao dịch (từ danh mục transactionType, lấy trường Code)", example = "GR")
    String transCode;

    @Schema(description = "Loại giao dịch (từ danh mục transactionType, lấy trường Type)", example = "GOODS_RECEIPT")
    String transType;

    @Schema(description = "Ngày giao dịch", example = "2026-05-04T00:00:00+0700")
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant transDate;

    @Schema(description = "Loại giao dịch kho (GR/GI/...)", example = "GR")
    String transaction;

    @Schema(description = "ID kho/nhà máy (Site)", example = "1")
    Long siteId;

    @Schema(description = "Kỳ hạch toán", example = "2026-05")
    String period;

    @Schema(description = "Loại tiền tệ", example = "VND")
    String currency;

    @Schema(description = "Loại tỷ giá (từ danh mục Loại tỷ giá)", example = "OFFICIAL")
    String exchangeType;

    @Schema(description = "Tỷ giá", example = "24500.0")
    Double exchangeRate;

    @Schema(description = "Ngày hiệu lực tỷ giá", example = "2026-05-04T00:00:00+0700")
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant exchangeEffectDate;

    @Schema(description = "Ngày chứng từ", example = "2026-05-04T00:00:00+0700")
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant documentDate;

    @Schema(description = "Ngày hết hạn giao dịch", example = "2026-12-31T00:00:00+0700")
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant expiredDate;

    @Schema(description = "Ngày đóng yêu cầu", example = "2026-06-01T00:00:00+0700")
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssXXX",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant closeDate;

    @Schema(description = "Trạng thái yêu cầu (OPEN/CLOSED/CANCELLED)", example = "OPEN")
    String requestStatus;

    @Schema(description = "Tổng giá vốn hàng hóa", example = "50000000.00")
    BigDecimal totalAmount;

    @Schema(description = "Diễn giải / ghi chú phiếu nhập kho", example = "Nhập kho theo PO số PO-2026-001")
    String description;

    @Schema(description = "ID người phụ trách", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    String responsibleId;

    @Schema(description = "ID tiến trình phê duyệt (Process Instance)", example = "123456789")
    Long processInstanceId;

    @Schema(description = "Trạng thái quy trình (OPEN/APPROVED/REJECTED)", example = "OPEN")
    String state;

    @Schema(description = "Danh sách dòng chi tiết phiếu nhập kho")
    List<GrTransactionDTO> transactions;

    @Builder.Default
    @Schema(description = "Tự động đồng bộ tồn kho sau khi lưu", example = "false")
    boolean syncAuto = false;

    public GrHeaderDTO(
            Long id, String code, String name, String type, String contractNo, String refCode, String refType,
            String transCode, String transType, Instant transDate, String period, String transaction,
            Long siteId, String currency, String exchangeType, Double exchangeRate,
            Instant exchangeEffectDate, Instant documentDate, Instant expiredDate, Instant closeDate, String requestStatus,
            BigDecimal totalAmount, String description, String responsibleId, Long processInstanceId, String state,
            Long companyId, Instant createDate, String createBy, Instant modifiedDate,
            String updateBy, Long version, Integer status
    ) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.contractNo = contractNo;
        this.refCode = refCode;
        this.refType = refType;
        this.transCode = transCode;
        this.transType = transType;
        this.transDate = transDate;
        this.period = period;
        this.transaction = transaction;
        this.siteId = siteId;
        this.currency = currency;
        this.exchangeType = exchangeType;
        this.exchangeRate = exchangeRate;
        this.exchangeEffectDate = exchangeEffectDate;
        this.documentDate = documentDate;
        this.expiredDate = expiredDate;
        this.closeDate = closeDate;
        this.requestStatus = requestStatus;
        this.totalAmount = totalAmount;
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;

        // Info Audit
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

}
