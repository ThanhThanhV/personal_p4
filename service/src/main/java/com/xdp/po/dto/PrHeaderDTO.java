package com.xdp.po.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.po.dto.projection.PrHeaderProjection;
import com.xdp.scm_po.sdk.dto.XDPBaseDTO;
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
// Yeu cau mua hang
public class PrHeaderDTO extends XDPBaseDTO {

    Long checkId;

    String code;

    String name;

    String type;

    // Loai giao dich lay tu MD transactionType lay truong Code
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    String transType;

    // Loai mua hang: Tap trung/Phi tap trung (Centralized/Decentralized)
    String purchaseType;

    String currency;

    // Ty gia
    Double exchangeRate;

    // Loai ty gia
    String exchangeType;

    String referType;

    String referNo;

    // So hop dong
    String contractNo;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date exchangeEffectDate;

    // Tong tien nguyen te
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount * exchangeRate
    BigDecimal baseAmount;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date requestDate;

    // Nguoi yeu cau
    String requester;

    Long orgId;

    Long empId;

    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    // Ngay co hang
    Date promiseDate;

    // Ngay het han (Dao han)
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date dueDate;

    // Ngay dong yeu cau
    @Temporal(TemporalType.TIMESTAMP)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Date closeDate;

    // Ky han thanh toan (Lay tu Category Ky han thanh toan)
    String paymentTerm;

    // Ky han thanh toan (Ngay)
    Double paymentTermDay;

    // Trang thai yeu cau
    String requestStatus;

    String description;

    // Nguoi phu trach
    String responsibleId;

    Long processInstanceId;

    String state;

    @Builder.Default
    List<PrTransactionDTO> transactions = new ArrayList<>();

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
