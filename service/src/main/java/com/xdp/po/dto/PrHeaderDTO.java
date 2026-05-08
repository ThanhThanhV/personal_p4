package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.dto.projection.PrHeaderProjection;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@FieldDefaults(level = AccessLevel.PRIVATE)
@Schema(description = "Yêu cầu mua hàng (Purchase Requisition Header) - thông tin chứng từ yêu cầu mua")
// Yeu cau mua hang
public class PrHeaderDTO extends XDPBaseDTO {

    @Schema(description = "ID kiểm tra trùng lặp", example = "100001")
    Long checkId;

    @Schema(description = "Số chứng từ yêu cầu mua hàng", example = "PR-2026-001")
    String code;

    @Schema(description = "Tên/mô tả yêu cầu mua hàng", example = "Yêu cầu mua thép tháng 5/2026")
    String name;

    @Schema(description = "Loại chứng từ", example = "STANDARD")
    String type;

    @Schema(description = "Mã loại giao dịch (từ danh mục transactionType)", example = "PR")
    // Loai giao dich lay tu MD transactionType lay truong Code
    String transCode;

    @Schema(description = "Loại giao dịch (từ danh mục transactionType)", example = "PURCHASE_REQUISITION")
    // Loai giao dich lay tu MD transactionType lay truong Type
    String transType;

    @Schema(description = "Loại mua hàng: Tập trung/Phi tập trung", example = "CENTRALIZED")
    // Loai mua hang: Tap trung/Phi tap trung (Centralized/Decentralized)
    String purchaseType;

    @Schema(description = "Loại tiền tệ", example = "VND")
    String currency;

    @Schema(description = "Tỷ giá", example = "24500.0")
    // Ty gia
    Double exchangeRate;

    @Schema(description = "Loại tỷ giá", example = "OFFICIAL")
    // Loai ty gia
    String exchangeType;

    @Schema(description = "Loại tham chiếu", example = "PR")
    String referType;

    @Schema(description = "Số tham chiếu", example = "REF-2026-001")
    String referNo;

    @Schema(description = "Số hợp đồng tham chiếu", example = "HD-2026-001")
    // So hop dong
    String contractNo;

    @Schema(description = "Ngày hiệu lực tỷ giá", example = "2026-05-04T00:00:00+0700")
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date exchangeEffectDate;

    @Schema(description = "Tổng tiền nguyên tệ", example = "50000000.00")
    // Tong tien nguyen te
    BigDecimal totalAmount;

    @Schema(description = "Tổng tiền bản tệ (totalAmount × exchangeRate)", example = "50000000.00")
    // Tong tien ban te = totalAmount * exchangeRate
    BigDecimal baseAmount;

    @Schema(description = "Ngày yêu cầu mua hàng", example = "2026-05-04T00:00:00+0700")
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date requestDate;

    @Schema(description = "Người yêu cầu mua hàng", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi yeu cau
    String requester;

    @Schema(description = "ID tổ chức", example = "5")
    Long orgId;

    @Schema(description = "ID nhân viên yêu cầu", example = "200")
    Long empId;

    @Schema(description = "Ngày có hàng dự kiến", example = "2026-05-15T00:00:00+0700")
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    // Ngay co hang
    Date promiseDate;

    @Schema(description = "Ngày hết hạn (đáo hạn)", example = "2026-06-30T00:00:00+0700")
    // Ngay het han (Dao han)
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date dueDate;

    @Schema(description = "Ngày đóng yêu cầu", example = "2026-06-01T00:00:00+0700")
    // Ngay dong yeu cau
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date closeDate;

    @Schema(description = "Kỳ hạn thanh toán (từ danh mục)", example = "NET30")
    // Ky han thanh toan (Lay tu Category Ky han thanh toan)
    String paymentTerm;

    @Schema(description = "Số ngày kỳ hạn thanh toán", example = "30.0")
    // Ky han thanh toan (Ngay)
    Double paymentTermDay;

    @Schema(description = "Trạng thái yêu cầu (OPEN/APPROVED/REJECTED/CANCELLED)", example = "OPEN")
    // Trang thai yeu cau
    String requestStatus;

    @Schema(description = "Diễn giải / ghi chú yêu cầu mua hàng", example = "Yêu cầu mua thép tháng 5/2026")
    String description;

    @Schema(description = "ID người phụ trách", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi phu trach
    String responsibleId;

    @Schema(description = "ID tiến trình phê duyệt (Process Instance)", example = "123456789")
    Long processInstanceId;

    @Schema(description = "Trạng thái quy trình (OPEN/APPROVED/REJECTED)", example = "OPEN")
    String state;

    @Builder.Default
    @Schema(description = "Danh sách dòng chi tiết yêu cầu mua hàng")
    List<PrTransactionDTO> transactions = new ArrayList<>();

    @Schema(description = "Danh sách dòng chi tiết (alternative field)")
    List<PrTransactionDTO> prTransactionDTOs;

    public PrHeaderDTO(Long id, String code, String name, String type, String transCode, String transType,
                       String purchaseType, String currency, Double exchangeRate, String exchangeType,
                       String referType, String referNo, String contractNo,
                       Date exchangeEffectDate, BigDecimal totalAmount,
                       BigDecimal baseAmount, Date requestDate, String requester,
                       Long orgId, Long empId, Date promiseDate, Date dueDate, Date closeDate,
                       String paymentTerm, Double paymentTermDay, String requestStatus,
                       String description, String responsibleId, Long processInstanceId, String state,
                       Long companyId, Date createDate, String createBy, Date modifiedDate,
                       String updateBy, Long version, Integer status) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.type = type;
        this.transCode = transCode;
        this.transType = transType;
        this.purchaseType = purchaseType;
        this.currency = currency;
        this.exchangeRate = exchangeRate;
        this.exchangeType = exchangeType;
        this.referType = referType;
        this.referNo = referNo;
        this.contractNo = contractNo;
        this.exchangeEffectDate = exchangeEffectDate;
        this.totalAmount = totalAmount;
        this.baseAmount = baseAmount;
        this.requestDate = requestDate;
        this.requester = requester;
        this.orgId = orgId;
        this.empId = empId;
        this.promiseDate = promiseDate;
        this.dueDate = dueDate;
        this.closeDate = closeDate;
        this.requestStatus = requestStatus;
        this.paymentTerm = paymentTerm;
        this.paymentTermDay = paymentTermDay;
        this.description = description;
        this.responsibleId = responsibleId;
        this.processInstanceId = processInstanceId;
        this.state = state;
        setAuditFields(companyId, createDate, createBy, modifiedDate, updateBy, version, status);
    }

    public static PrHeaderDTO toDTO(PrHeaderProjection p) {
        return PrHeaderDTO.builder()
                .id(p.getId())
                .code(p.getCode())
                .name(p.getName())
                .type(p.getType())
                .transCode(p.getTransCode())
                .transType(p.getTransType())
                .currency(p.getCurrency())
                .exchangeRate(p.getExchangeRate())
                .exchangeType(p.getExchangeType())
                .referType(p.getReferType())
                .referNo(p.getReferNo())
                .contractNo(p.getContractNo())
                .exchangeEffectDate(p.getExchangeEffectDate())
                .totalAmount(p.getTotalAmount())
                .baseAmount(p.getBaseAmount())
                .requestDate(p.getRequestDate())
                .requester(p.getRequester())
                .orgId(p.getOrgId())
                .empId(p.getEmpId())
                .promiseDate(p.getPromiseDate())
                .dueDate(p.getDueDate())
                .closeDate(p.getCloseDate())
                .paymentTerm(p.getPaymentTerm())
                .paymentTermDay(p.getPaymentTermDay())
                .requestStatus(p.getRequestStatus())
                .description(p.getDescription())
                .responsibleId(p.getResponsibleId())
                .processInstanceId(p.getProcessInstanceId())
                .state(p.getState())
                .companyId(p.getCompanyId())
                .createDate(p.getCreateDate())
                .createBy(p.getCreateBy())
                .modifiedDate(p.getModifiedDate())
                .updateBy(p.getUpdateBy())
                .version(p.getVersion())
                .status(p.getStatus())
                .build();
    }

    public Date getDueDate() {
        if (dueDate == null) {
            if (requestDate != null && paymentTermDay != null) {
                dueDate = Date.from(requestDate.toInstant().plus(paymentTermDay.longValue(), ChronoUnit.DAYS));
            }
            return null;
        }
        return dueDate;
    }

}
