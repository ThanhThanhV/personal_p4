package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.projection.PrHeaderProjection;
import com.xdp.po.utils.ApplicationConstants;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

    @Schema(description = "Loại mua hàng: Mua sắm tập trung (centralized) / Bộ phận tự thực hiện (decentralized)", example = "centralized")
    // Loai mua hang: Mua sắm tập trung / Bộ phận tự thực hiện (Centralized/Decentralized)
    String purchaseType;

    @Schema(description = "Loại tiền tệ", example = "VND")
    String currency;

    @Schema(description = "Tỷ giá", example = "24500.0")
    // Ty gia
    BigDecimal exchangeRate;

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
    Instant exchangeEffectDate;

    @Schema(description = "Tổng tiền nguyên tệ", example = "50000000.00")
    // Tong tien nguyen te
    BigDecimal totalAmount;

    @Schema(description = "Tổng tiền bản tệ (totalAmount × exchangeRate)", example = "50000000.00")
    // Tong tien ban te = totalAmount * exchangeRate
    BigDecimal baseAmount;

    @Schema(description = "Ngày yêu cầu mua hàng", example = "2026-05-04T00:00:00+0700")
    Instant requestDate;

    @Schema(description = "Người yêu cầu mua hàng", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi yeu cau
    String requester;

    @Schema(description = "ID tổ chức", example = "5")
    Long orgId;

    @Schema(description = "ID nhân viên yêu cầu", example = "200")
    Long empId;

    @Schema(description = "Ngày có hàng dự kiến", example = "2026-05-15T00:00:00+0700")
    // Ngay co hang
    Instant promiseDate;

    @Schema(description = "Ngày hết hạn (đáo hạn)", example = "2026-06-30T00:00:00+0700")
    // Ngay het han (Dao han)
    Instant dueDate;

    @Schema(description = "Ngày đóng yêu cầu", example = "2026-06-01T00:00:00+0700")
    // Ngay dong yeu cau
    Instant closeDate;

    @Schema(description = "Kỳ hạn thanh toán (từ danh mục)", example = "NET30")
    // Ky han thanh toan (Lay tu Category Ky han thanh toan)
    String paymentTerm;

    @Schema(description = "Số ngày kỳ hạn thanh toán", example = "30.0")
    // Ky han thanh toan (Ngay)
    BigDecimal paymentTermDay;

    @Schema(description = "Trạng thái yêu cầu (OPEN/APPROVED/REJECTED/CANCELLED)", example = "OPEN")
    // Trang thai yeu cau
    String requestStatus;

    @Schema(description = "Diễn giải / ghi chú yêu cầu mua hàng", example = "Yêu cầu mua thép tháng 5/2026")
    String description;

    @Schema(description = "ID người phụ trách", example = "d5ef284b-0b3d-40ff-9891-755c87e2a5d3")
    // Nguoi phu trach
    String responsibleId;

    @Schema(description = "Workflow Config")
    @Builder.Default
    Map<String, Object> workflowConfig = new HashMap<>();

    @Builder.Default
    @Schema(description = "Danh sách dòng chi tiết yêu cầu mua hàng")
    List<PrTransactionDTO> transactions = new ArrayList<>();

    @Schema(description = "Danh sách dòng chi tiết (alternative field)")
    List<PrTransactionDTO> prTransactionDTOs;

    public void buildConfigWorkflow() {
        if (workflowConfig == null) {
            workflowConfig = new HashMap<>();
        }
        workflowConfig.put("refApp", ApplicationConstants.Application.SCM_PO_SERVICE.getValue());
        workflowConfig.put("refEntity", ApplicationConstants.Entity.pr_header.getValue());
        workflowConfig.put("refType", ApplicationConstants.WorkflowRootType.PR.name());
        workflowConfig.put("refId", getId());
    }

    public void init(RequestContext context) {
        Instant now = context.getRequestTime();

        this.setId(SnowflakeId.getInstance().nextId());

        // Audit
        this.setCreateDate(now);
        this.setCreateBy(context.getRequester());
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
        this.setStatus(ApplicationConstants.STATUS_NEW);
        this.setVersion(0L);
        this.setNew(true);
    }

    public PrHeaderDTO(Long id, String code, String name, String type, String transCode, String transType,
                       String purchaseType, String currency, BigDecimal exchangeRate, String exchangeType,
                       String referType, String referNo, String contractNo,
                       Instant exchangeEffectDate, BigDecimal totalAmount,
                       BigDecimal baseAmount, Instant requestDate, String requester,
                       Long orgId, Long empId, Instant promiseDate, Instant dueDate, Instant closeDate,
                       String paymentTerm, BigDecimal paymentTermDay, String requestStatus,
                       String description, String responsibleId,
                       Long companyId, Instant createDate, String createBy, Instant modifiedDate,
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
                .purchaseType(p.getPurchaseType())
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
                .companyId(p.getCompanyId())
                .createDate(p.getCreateDate())
                .createBy(p.getCreateBy())
                .modifiedDate(p.getModifiedDate())
                .updateBy(p.getUpdateBy())
                .version(p.getVersion())
                .status(p.getStatus())
                .build();
    }

    public void update(RequestContext context, PrHeaderDTO dto) {
        Instant now = context.getRequestTime();

        this.setName(dto.getName());
        this.setType(dto.getType());
        this.setTransCode(dto.getTransCode());
        this.setTransType(dto.getTransType());
        this.setCurrency(dto.getCurrency());
        this.setExchangeRate(dto.getExchangeRate());
        this.setExchangeEffectDate(dto.getExchangeEffectDate());
        this.setDueDate(dto.getDueDate());
        this.setRequestDate(dto.getRequestDate());
        this.setReferNo(dto.getReferNo());
        this.setContractNo(dto.getContractNo());
        this.setExchangeType(dto.getExchangeType());
        this.setReferType(dto.getReferType());
        this.setRequester(dto.getRequester());
        this.setOrgId(dto.getOrgId());
        this.setEmpId(dto.getEmpId());
        this.setPromiseDate(dto.getPromiseDate());
        this.setPaymentTerm(dto.getPaymentTerm());
        this.setPaymentTermDay(dto.getPaymentTermDay());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public Instant getDueDate() {
        if (dueDate == null) {
            if (requestDate != null && paymentTermDay != null) {
                return requestDate.plus(
                        paymentTermDay.longValue(),
                        ChronoUnit.DAYS
                );
            }
            return null;
        }
        return dueDate;
    }

}
