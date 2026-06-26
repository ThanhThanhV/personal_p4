package com.xdp.po.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.xdp.lib.dto.RequestContext;
import com.xdp.lib.models.PersistableEntity;
import com.xdp.lib.utils.SnowflakeId;
import com.xdp.po.dto.PrHeaderDTO;
import com.xdp.po.utils.ApplicationConstants;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Entity
@Setter
@Getter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "pr_header",
        indexes = {
                @Index(name = "pr_header_unique", columnList = "companyId, code", unique = true),
                @Index(name = "pr_header_idx_org_id", columnList = "companyId, orgId"),
                @Index(name = "pr_header_idx_status", columnList = "companyId, status"),
        }
)
@IdClass(Identity.class)
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(allowSetters = true, value = {"companyId"})
@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
// Yeu cau mua hang (Purchase Requisition Header)
public class PrHeader extends PersistableEntity<Long> {

    @Id
    Long id;

    String code;

    String name;

    String type;

    @Column(name = "purchase_type", length = 30)
    String purchaseType;

    // Loai giao dich lay tu MD transactionType lay truong Code
    @Column(length = 15)
    String transCode;

    // Loai giao dich lay tu MD transactionType lay truong Type
    @Column(length = 15)
    String transType;

    @Column(nullable = false, length = 15)
    String currency;

    // Ti gia
    @Column(nullable = false)
    Double exchangeRate;

    String exchangeType;

    // Doi tuong phat sinh yeu cau
    // @Column(nullable = false)
    String referType;

    // Doi tuong tham chieu
    // @Column(nullable = false)
    String referNo;

    // So hop dong
    @Column(length = 30)
    String contractNo;

    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant exchangeEffectDate;

    // Tong tien nguyen te
    BigDecimal totalAmount;

    // Tong tien ban te = totalAmount  * exchangeRate
    BigDecimal baseAmount;

    // Ngay yeu cau co hang
    @Column(nullable = false, columnDefinition = "TIMESTAMP WITH TIME ZONE")
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    Instant requestDate;

    // Nguoi yeu cau
    String requester;

    @Column(nullable = false)
    Long orgId;

    Long empId;

    // Ngay co hang
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant promiseDate;

    // Ngay het han (Dao han)
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant dueDate;

    // Ngay dong yeu cau
    @JsonFormat(
            shape = JsonFormat.Shape.STRING,
            pattern = "yyyy-MM-dd'T'HH:mm:ssZ",
            timezone = "Asia/Ho_Chi_Minh"
    )
    @Column(columnDefinition = "TIMESTAMP WITH TIME ZONE")
    Instant closeDate;

    // Ky han thanh toan (Lay tu Category Ky han thanh toan)
    String paymentTerm;

    // Ky han thanh toan (Ngay)
    Double paymentTermDay;

    // Trang thai yeu cau
    String requestStatus;

    @Column(columnDefinition = "text")
    String description;

    // Nguoi phu trach
    @Column(name = "responsible_id")
    String responsibleId;

    public static PrHeader clone(RequestContext context, PrHeader entity) {
        Instant now = context.getRequestTime();
        Long id = SnowflakeId.getInstance().nextId();

        return PrHeader.builder()
                .id(id)
                .code(Optional.ofNullable(entity.getCode()).orElse(String.valueOf(id)))
                .name(entity.getName())
                .type(entity.getType())
                .purchaseType(entity.getPurchaseType())
                .transCode(entity.getTransCode())
                .transType(entity.getTransType())
                .currency(entity.getCurrency())
                .exchangeRate(entity.getExchangeRate())
                .exchangeEffectDate(entity.getExchangeEffectDate())
                .totalAmount(entity.getTotalAmount())
                .baseAmount(entity.getBaseAmount())
                .requestDate(entity.getRequestDate())
                .referType(entity.getReferType())
                .referNo(entity.getReferNo())
                .contractNo(entity.getContractNo())
                .exchangeType(entity.getExchangeType())
                .requester(entity.getRequester())
                .orgId(entity.getOrgId())
                .empId(entity.getEmpId())
                .dueDate(entity.getDueDate())
                .closeDate(entity.getCloseDate())
                .promiseDate(entity.getPromiseDate())
                .paymentTerm(entity.getPaymentTerm())
                .paymentTermDay(entity.getPaymentTermDay())
                .requestStatus(ApplicationConstants.BusinessStatus.OPEN.getValue())
                .description(entity.getDescription())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public static PrHeader of(RequestContext context, PrHeaderDTO dto) {
        Instant now = context.getRequestTime();
        Long id = SnowflakeId.getInstance().nextId();

        return PrHeader.builder()
                .id(id)
                .code(Optional.ofNullable(dto.getCode()).orElse(String.valueOf(id)))
                .name(dto.getName())
                .type(dto.getType())
                .purchaseType(dto.getPurchaseType())
                .transCode(dto.getTransCode())
                .transType(dto.getTransType())
                .currency(dto.getCurrency())
                .exchangeRate(dto.getExchangeRate())
                .exchangeEffectDate(dto.getExchangeEffectDate())
                .totalAmount(dto.getTotalAmount())
                .baseAmount(dto.getBaseAmount())
                .requestDate(dto.getRequestDate())
                .referType(dto.getReferType())
                .referNo(dto.getReferNo())
                .contractNo(dto.getContractNo())
                .exchangeType(dto.getExchangeType())
                .requester(dto.getRequester())
                .orgId(dto.getOrgId())
                .empId(dto.getEmpId())
                .dueDate(dto.getDueDate())
                .closeDate(dto.getCloseDate())
                .promiseDate(dto.getPromiseDate())
                .paymentTerm(dto.getPaymentTerm())
                .paymentTermDay(dto.getPaymentTermDay())
                .requestStatus(Optional.ofNullable(dto.getRequestStatus()).orElse(ApplicationConstants.BusinessStatus.OPEN.getValue()))
                .description(dto.getDescription())
                .companyId(context.getCompanyId())
                .createBy(context.getRequester())
                .updateBy(context.getRequester())
                .createDate(now)
                .modifiedDate(now)
                .status(ApplicationConstants.STATUS_NEW)
                .build();
    }

    public void changeStatus(RequestContext context, Integer status) {
        Instant now = context.getRequestTime();

        this.setStatus(status);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void update(RequestContext context, PrHeaderDTO dto) {
        Instant now = context.getRequestTime();

        this.setName(dto.getName());
        this.setType(dto.getType());
        this.setPurchaseType(dto.getPurchaseType());
        this.setTransCode(dto.getTransCode());
        this.setTransType(dto.getTransType());
        this.setCurrency(dto.getCurrency());
        this.setExchangeRate(dto.getExchangeRate());
        this.setExchangeEffectDate(dto.getExchangeEffectDate());
        this.setDueDate(dto.getDueDate());
        // this.setCloseDate(dto.getCloseDate());
        // this.setTotalAmount(dto.getTotalAmount());
        // this.setBaseAmount(dto.getBaseAmount());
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
        // this.setRequestStatus(dto.getRequestStatus());
        this.setDescription(dto.getDescription());

        // Audit
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
    }

    public void updateRequestStatus(RequestContext context) {
        Instant now = context.getRequestTime();

        this.setCloseDate(now);
        this.setModifiedDate(now);
        this.setUpdateBy(context.getRequester());
        this.setRequestStatus(ApplicationConstants.BusinessStatus.CLOSE.getValue());
    }

}